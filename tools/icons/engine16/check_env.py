# -*- coding: utf-8 -*-
import sys

import torch


def main():
    print('python', sys.version.split()[0])
    print('torch', torch.__version__, '| cuda build', torch.version.cuda)
    print('cuda available', torch.cuda.is_available())
    if torch.cuda.is_available():
        print('gpu', torch.cuda.get_device_name(0))
        free, total = torch.cuda.mem_get_info()
        print('vram free %.0f MB / total %.0f MB' % (free / 1048576, total / 1048576))
    import diffusers
    import transformers
    print('diffusers', diffusers.__version__)
    print('transformers', transformers.__version__)


if __name__ == '__main__':
    main()
