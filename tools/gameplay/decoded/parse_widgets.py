# -*- coding: utf-8 -*-
"""parse_widgets.py -- turn a UMG WidgetBlueprint JSON into a tree of layout records.

How UMG stores this, established from the extracted files rather than assumed:

  * every Export has a ClassIndex; negative means Imports[-ClassIndex-1], which gives
    the real widget class (CanvasPanel, TextBlock, Border, ...);
  * the `WidgetTree` export's `RootWidget` is an object index into Exports;
  * a panel carries `Slots`, an array of object indices pointing at slot exports;
  * a slot export carries `LayoutData` (members: Anchors, Offsets, Alignment,
    ZOrder), `Parent`, and `Content` (the child widget index);
  * omitted members are UE defaults, so a missing Anchors means (0,0,0,0).

The output keeps pixel offsets verbatim (exact) and also gives the anchor fractions,
because a normalised x/y needs a reference resolution that the asset does not store.
When the reference resolution cannot be derived, the normalised column is reported as
unknown instead of invented.
"""
import io
import json
import os
import sys


def prop(ex, name):
    for p in (ex.get('Data') or []):
        if isinstance(p, dict) and p.get('Name') == name:
            return p.get('Value')
    return None


def ref(value, n_exports):
    """Object property value -> export index, or None.

    UAssetAPI stores object references 1-based: positive v means export v-1, negative
    v means import -v-1. Measured across eight HUD widgets, the 1-based reading put
    100% of slot parents on panel classes and 100% of slot contents on widget
    classes; the 0-based reading mis-resolved 4-16 per file and sometimes pointed a
    child at another slot. So this conversion is not cosmetic -- without it every
    tree came out as just its root.
    """
    if not isinstance(value, int):
        return None
    if 0 < value <= n_exports:
        return value - 1
    return None


def struct_members(value):
    """A StructPropertyData's Value is a list of member properties."""
    if isinstance(value, dict):
        return value.get('Data') or []
    if isinstance(value, list):
        # some builds wrap the struct in a single-element list
        for v in value:
            if isinstance(v, dict) and v.get('Data'):
                return v.get('Data')
        # or the list is already the members
        if value and isinstance(value[0], dict) and 'Name' in value[0]:
            return value
    return []


def member(members, name):
    for m in members:
        if isinstance(m, dict) and m.get('Name') == name:
            return m.get('Value')
    return None


def fnum(x, default=0.0):
    try:
        return float(x)
    except (TypeError, ValueError):
        return default


class Widgets(object):
    def __init__(self, d):
        self.d = d
        self.ex = d.get('Exports') or []
        self.im = d.get('Imports') or []
        self.slots = {}

    def class_of(self, idx):
        e = self.ex[idx]
        ci = e.get('ClassIndex')
        if isinstance(ci, int) and ci < 0:
            j = -ci - 1
            if 0 <= j < len(self.im):
                im = self.im[j]
                return im.get('ObjectName') or im.get('ClassName') or '?'
        if isinstance(ci, int) and ci > 0 and ci < len(self.ex):
            return self.ex[ci].get('ObjectName')
        return '?'

    def layout(self, slot_idx):
        ex = self.ex[slot_idx]
        ld = struct_members(prop(ex, 'LayoutData'))
        anchors = member(ld, 'Anchors')
        offsets = member(ld, 'Offsets')
        align = member(ld, 'Alignment')
        z = member(ex, 'ZOrder')

        def vec2(v):
            ms = struct_members(v) if v is not None else []
            return (fnum(member(ms, 'X')), fnum(member(ms, 'Y')))

        def margin(v):
            ms = struct_members(v) if v is not None else []
            return dict(l=fnum(member(ms, 'Left')), t=fnum(member(ms, 'Top')),
                        r=fnum(member(ms, 'Right')), b=fnum(member(ms, 'Bottom')))

        ams = struct_members(anchors) if anchors is not None else []
        return dict(
            anchors=dict(
                min=vec2(member(ams, 'Minimum')) if ams else (0.0, 0.0),
                max=vec2(member(ams, 'Maximum')) if ams else (0.0, 0.0),
            ),
            anchors_present=bool(ams),
            offsets=margin(offsets) if offsets is not None else
            dict(l=0.0, t=0.0, r=0.0, b=0.0),
            alignment=vec2(align) if align is not None else (0.0, 0.0),
            z=int(z) if isinstance(z, (int, float)) else 0,
        )

    def slot_children(self, panel_idx):
        """Slot indices of a panel, in order.

        `Slots` is an array of ObjectPropertyData records, each with its own 1-based
        `Value`; `ref()` converts it.
        """
        v = prop(self.ex[panel_idx], 'Slots')
        out = []
        if isinstance(v, list):
            for x in v:
                idx = ref(x, len(self.ex)) if isinstance(x, int) else \
                    ref(x.get('Value'), len(self.ex)) if isinstance(x, dict) else None
                if idx is not None:
                    out.append(idx)
        elif isinstance(v, int):
            idx = ref(v, len(self.ex))
            if idx is not None:
                out.append(idx)
        return out

    def leaf_extras(self, idx):
        """Text / brush / colour for leaves, when present."""
        ex = self.ex[idx]
        out = {}
        txt = prop(ex, 'Text')
        if isinstance(txt, str):
            out['text'] = txt
        elif isinstance(txt, dict):
            for k in ('SourceString', 'CultureInvariantString', 'Value'):
                if isinstance(txt.get(k), str):
                    out['text'] = txt[k]
                    break
        col = prop(ex, 'ColorAndOpacity')
        vis = prop(ex, 'Visibility')
        if isinstance(vis, str):
            out['visibility'] = vis
        return out

    def walk(self, idx, path, depth, out, layout=None, seen=None):
        """Append one record per widget, exactly once, then recurse into panels.

        The record is created here and nowhere else: attaching the slot layout here
        (passed in by the caller) keeps layout and widget on the same line and
        avoids the earlier double-append where every node appeared twice.
        """
        if seen is None:
            seen = set()
        if idx in seen:
            return
        seen.add(idx)
        rec = dict(index=idx, name=self.ex[idx].get('ObjectName'),
                   cls=self.class_of(idx), path=path, depth=depth)
        if layout:
            rec.update(layout)
        rec.update(self.leaf_extras(idx))
        out.append(rec)

        for si in self.slot_children(idx):
            if not (0 <= si < len(self.ex)):
                continue
            lay = self.layout(si)
            content = ref(prop(self.ex[si], 'Content'), len(self.ex))
            if content is None:
                continue
            cpath = path + '/' + str(self.ex[content].get('ObjectName'))
            self.walk(content, cpath, depth + 1, out, lay, seen)

    def build(self):
        tree_idx = None
        for i, e in enumerate(self.ex):
            if e.get('ObjectName') == 'WidgetTree':
                tree_idx = i
                break
        if tree_idx is None:
            return []
        root = ref(prop(self.ex[tree_idx], 'RootWidget'), len(self.ex))
        if root is None:
            return []
        out = []
        self.walk(root, str(self.ex[root].get('ObjectName')), 0, out)
        return out
