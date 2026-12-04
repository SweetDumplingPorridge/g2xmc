"""Rebuild Minecraft mob models as Blender armatures + skinned meshes.

Usage (Blender 4.x):
    blender --python blender_import.py
or inside Blender: Scripting > Open > Run Script.

Every *.json in this folder becomes:
  <name>_rig   armature, one bone per model part, hierarchy preserved
  <name>       mesh, one vertex group per part (weight 1.0)
Units are Minecraft pixels (1 = 1/16 block); Y is flipped so the model stands up.
"""
import glob
import json
import math
import os

import bpy
from mathutils import Vector

FACES = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1),
         (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
HERE = os.path.dirname(os.path.abspath(__file__))


def conv(p):
    return Vector((p[0] / 16.0, -p[1] / 16.0, p[2] / 16.0))


def rotate(v, rot):
    x, y, z = v
    rx, ry, rz = rot
    if rz:
        c, s = math.cos(rz), math.sin(rz)
        x, y = x * c - y * s, x * s + y * c
    if ry:
        c, s = math.cos(ry), math.sin(ry)
        x, z = x * c + z * s, -x * s + z * c
    if rx:
        c, s = math.cos(rx), math.sin(rx)
        y, z = y * c - z * s, y * s + z * c
    return Vector((x, y, z))


def build(data, collection):
    name = data["model"]

    arm_data = bpy.data.armatures.new(name + "_arm")
    rig = bpy.data.objects.new(name + "_rig", arm_data)
    collection.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    bpy.ops.object.mode_set(mode="EDIT")

    bones = {}
    for part in data["parts"]:
        bone = arm_data.edit_bones.new(part["name"])
        head = conv(part["pivot"])
        bone.head = head
        bone.tail = head + Vector((0.0, 0.15, 0.0))
        bones[part["name"]] = bone
    for part in data["parts"]:
        parent = part.get("parent")
        if parent:
            bones[part["name"]].parent = bones[parent]

    bpy.ops.object.mode_set(mode="OBJECT")

    verts, faces, groups = [], [], {}
    for part in data["parts"]:
        if not part["cubes"]:
            continue
        start = len(verts)
        px, py, pz = part["pivot"]
        for cube in part["cubes"]:
            x0, y0, z0, x1, y1, z1 = cube
            corners = [(x0, y0, z0), (x1, y0, z0), (x0, y0, z1), (x1, y0, z1),
                       (x0, y1, z0), (x1, y1, z0), (x0, y1, z1), (x1, y1, z1)]
            for c in corners:
                p = rotate(c, part["rot"])
                verts.append((p.x + px, -(p.y + py), p.z + pz))
            for f in FACES:
                faces.append(tuple(start + i for i in f))
            start += 8
        groups[part["name"]] = list(range(len(verts)))

    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata([(v[0] / 16.0, v[1] / 16.0, v[2] / 16.0) for v in verts], [], faces)
    mesh.update()
    obj = bpy.data.objects.new(name, mesh)
    collection.objects.link(obj)

    for bone_name, indices in groups.items():
        vg = obj.vertex_groups.new(name=bone_name)
        vg.add(indices, 1.0, "REPLACE")

    mod = obj.modifiers.new("Armature", "ARMATURE")
    mod.object = rig
    obj.parent = rig

    texture = os.path.join(HERE, "textures", name + ".png")
    if os.path.exists(texture):
        mat = bpy.data.materials.new(name + "_mat")
        mat.use_nodes = True
        nodes = mat.node_tree.nodes
        tex = nodes.new("ShaderNodeTexImage")
        tex.image = bpy.data.images.load(texture)
        nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.8, 0.8, 0.8, 1)
        mat.node_tree.links.new(tex.outputs["Color"], nodes["Principled BSDF"].inputs["Base Color"])
        obj.data.materials.append(mat)

    print("built", name, len(verts), "verts")


collection = bpy.data.collections.new("g2xmc_models")
bpy.context.scene.collection.children.link(collection)
for path in sorted(glob.glob(os.path.join(HERE, "*.json"))):
    with open(path, encoding="utf-8") as fh:
        build(json.load(fh), collection)
print("done: models in collection 'g2xmc_models'")
