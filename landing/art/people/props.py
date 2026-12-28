"""Cuts small things out of the paintings for the big name in the footer: img/things/<name>.webp

    python3 landing/art/people/props.py      (needs numpy and opencv-python-headless)
"""
import cv2
import numpy as np

from puppet import SITE, HERE, fill, grow, snap

THINGS = {
    'cat': ('quiet', 4, [[[74, 645], [82, 625], [88, 605], [105, 580], [130, 562], [165, 556], [200, 562], [232, 575], [236, 553], [246, 554], [266, 576], [302, 581], [330, 566], [337, 573], [330, 600], [332, 625], [330, 645], [324, 656], [331, 672], [315, 687], [290, 692], [262, 689], [215, 696], [175, 687], [120, 690], [92, 682], [74, 660]]], []),
    'teapot': ('tea', 4, [[[20, 535], [24, 515], [38, 506], [55, 508], [65, 512], [74, 497], [87, 492], [87, 480], [104, 480], [106, 491], [120, 496], [130, 507], [143, 525], [152, 508], [162, 500], [180, 505], [176, 512], [168, 522], [162, 552], [152, 566], [139, 570], [128, 588], [98, 593], [68, 588], [55, 575], [40, 565], [25, 550]]], [[[30, 531], [34, 520], [46, 516], [54, 521], [48, 535], [46, 552], [36, 545]]]),
    'plant': ('garden', 4, [[[20, 480], [20, 455], [32, 428], [48, 414], [75, 419], [40, 370], [36, 321], [60, 330], [84, 355], [94, 380], [92, 400], [92, 425], [98, 400], [104, 372], [98, 350], [110, 322], [128, 300], [147, 291], [146, 325], [130, 355], [110, 372], [112, 395], [120, 370], [150, 361], [183, 365], [170, 390], [148, 408], [112, 412], [104, 440], [102, 470], [112, 455], [111, 440], [125, 430], [148, 432], [160, 448], [161, 478], [145, 472], [114, 462], [104, 483], [140, 486], [146, 495], [144, 519], [140, 524], [130, 588], [118, 597], [70, 597], [57, 585], [46, 524], [39, 518], [39, 494], [50, 486], [84, 483], [76, 462], [70, 452], [50, 465], [30, 477]]], []),
    'lamp': ('alerts', 3, [[[957, 262], [975, 242], [1005, 228], [1014, 226], [1026, 209], [1040, 205], [1050, 206], [1056, 224], [1050, 236], [1102, 294], [1115, 300], [1114, 313], [1106, 318], [1080, 398], [1108, 402], [1111, 416], [1095, 425], [1060, 427], [1036, 420], [1031, 408], [1045, 400], [1068, 398], [1097, 316], [1092, 305], [1046, 244], [1049, 270], [1040, 308], [1030, 313], [1000, 303], [970, 283]]], []),
}

(SITE / 'img/things').mkdir(exist_ok=True)
for name, (painting, reach, inside, holes) in THINGS.items():
    picture = cv2.imread(str(HERE / f'paintings/{painting}.webp'), cv2.IMREAD_UNCHANGED)
    alpha = picture[..., 3].astype(np.float32) / 255
    colour = grow(picture[..., :3], alpha > .92)
    a = snap(fill(inside, alpha.shape) * (1 - (fill(holes, alpha.shape) if holes else 0)), colour, alpha, reach)
    if holes:
        a = np.minimum(a, 1 - fill(holes, alpha.shape))
    if name == 'plant':
        # The window between the stems.
        a[(cv2.cvtColor(colour, cv2.COLOR_BGR2LAB)[..., 0] > 165) & (np.arange(len(a))[:, None] < 484)] = 0
    a = cv2.morphologyEx((np.minimum(a, alpha) > .5).astype(np.uint8), cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5) if name != 'plant' else (3, 3)))
    a = cv2.GaussianBlur(a.astype(np.float32), (0, 0), .8)
    # The last pixels of the edge take the colour from inside, so that nothing of the old background shows.
    colour = grow(colour, cv2.erode((a > .9).astype(np.uint8), np.ones((3, 3), np.uint8)) > 0)
    ys, xs = np.nonzero(a > .02)
    cut = np.dstack([colour, np.round(a * 255).astype(np.uint8)])[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    cv2.imwrite(str(SITE / f'img/things/{name}.webp'), cut, [cv2.IMWRITE_WEBP_QUALITY, 92])
    print(name, cut.shape[1], cut.shape[0])
