#!/usr/bin/env python3
"""Fonds d'écran des thèmes (v0.26, v0.31) : Aurore (aurore la nuit, aube le jour), Carbone
(route de nuit et ses traînées de phares, autoroute grise le jour), Harmattan (nuit de savane sous la
lune, ciel de poussière ocre le jour).

Images dessinées par ce script (aucune photo extérieure), 1280 × 800, JPEG.
Lancer depuis la racine du dépôt : python3 scripts/fonds/generer_fonds.py
Demande numpy, Pillow et opencv-python.
"""
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

W, H = 1280, 800
OUT = Path(__file__).resolve().parents[2] / "app/src/main/res/drawable-nodpi"
rng = np.random.default_rng(7)
ys, xs = np.mgrid[0:H, 0:W].astype(np.float32)


def hexrgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def vertical(stops):
    """Dégradé vertical : liste (position 0..1, couleur)."""
    t = ys / (H - 1)
    img = np.zeros((H, W, 3), np.float32)
    for (p0, c0), (p1, c1) in zip(stops, stops[1:]):
        m = (t >= p0) & (t <= p1)
        k = ((t - p0) / max(p1 - p0, 1e-6))[..., None]
        img = np.where(m[..., None], hexrgb(c0) * (1 - k) + hexrgb(c1) * k, img)
    return img


def horizon(base, amp, freq, phase):
    """Ligne de collines : hauteur (en px) pour chaque x."""
    x = np.arange(W, dtype=np.float32)
    return base + amp * (np.sin(x * freq + phase) * 0.6 + np.sin(x * freq * 2.3 + phase * 1.7) * 0.3
                         + np.sin(x * freq * 5.1 + phase * 0.4) * 0.1)


def land(img, line, color, trees=0, tree_scale=1.0):
    mask = ys >= line[None, :]
    img[mask] = hexrgb(color)
    canvas = np.zeros((H, W), np.uint8)
    for _ in range(trees):  # acacias : tronc fin, couronne plate
        x = int(rng.integers(40, W - 40))
        base = int(line[x])
        s = tree_scale * float(rng.uniform(0.7, 1.3))
        top = int(base - 46 * s)
        fork = int(base - 26 * s)
        cv2.line(canvas, (x, base), (x + int(2 * s), fork), 255, max(2, int(3 * s)), cv2.LINE_AA)
        for dx in (-16, 4, 20):  # branches qui s'ouvrent vers la couronne
            cv2.line(canvas, (x + int(2 * s), fork), (x + int(dx * s), top + int(3 * s)), 255, max(1, int(2 * s)), cv2.LINE_AA)
        cv2.ellipse(canvas, (x + int(2 * s), top), (int(42 * s), int(7 * s)), 0, 0, 360, 255, -1, cv2.LINE_AA)
    a = (canvas / 255.0)[..., None]
    return img * (1 - a) + hexrgb(color) * a


def night():
    img = vertical([(0, "#03060D"), (0.45, "#07101F"), (0.78, "#0D1A30"), (1, "#0D1A30")])
    # étoiles
    n = 420
    sx, sy = rng.integers(0, W, n), rng.integers(0, int(H * 0.7), n)
    b = rng.uniform(0.25, 1.0, n) ** 2
    stars = np.zeros((H, W), np.float32)
    stars[sy, sx] = b
    stars = cv2.GaussianBlur(stars, (0, 0), 0.6) * 3
    img += stars[..., None] * 255 * 0.9
    # aurore : rubans sinueux, rayons verticaux, cyan vers violet
    aur = np.zeros((H, W, 3), np.float32)
    rays = cv2.GaussianBlur(rng.random((1, W)).astype(np.float32), (0, 0), 3).repeat(H, 0)
    rays = (rays - rays.min()) / (rays.max() - rays.min())
    for i, (cy, amp, f, ph, width, ca, cb, strength) in enumerate([
        (250, 70, 0.0042, 0.3, 95, "#22D3EE", "#8B5CF6", 1.0),
        (330, 50, 0.0061, 2.1, 70, "#2DD4BF", "#22D3EE", 0.75),
        (190, 40, 0.0035, 4.0, 60, "#8B5CF6", "#C084FC", 0.55),
    ]):
        center = cy + amp * np.sin(xs * f + ph) + 18 * np.sin(xs * f * 3.1 + ph)
        d = ys - center
        # bas net, haut qui s'efface en rayons
        band = np.where(d > 0, np.exp(-(d / (width * 0.4)) ** 2), np.exp(-(d / width) ** 2) * (0.45 + 0.55 * rays))
        k = (xs / W)[..., None]
        color = hexrgb(ca) * (1 - k) + hexrgb(cb) * k
        aur += band[..., None] * color * strength
    aur = cv2.GaussianBlur(aur, (0, 0), 4)
    img = 255 - (255 - img) * (1 - np.clip(aur / 255 * 0.85, 0, 1))  # écran
    # lueur à l'horizon et collines
    glow = np.exp(-((ys - 600) / 140) ** 2)[..., None] * hexrgb("#1E3A5F") * 0.6
    img += glow
    img = land(img, horizon(640, 22, 0.006, 1.0), "#0A1322")
    img = land(img, horizon(690, 16, 0.009, 3.0), "#050A14", trees=7, tree_scale=1.0)
    return img


def dawn():
    img = vertical([(0, "#8FA9D3"), (0.35, "#B9C7E4"), (0.62, "#F2D6C6"), (0.80, "#F8C9A6"), (1, "#F8C9A6")])
    sun = np.exp(-(((xs - 900) / 260) ** 2 + ((ys - 640) / 150) ** 2))[..., None]
    img = img * (1 - sun * 0.5) + hexrgb("#FFE6C2") * sun * 0.5
    # voiles de nuages
    noise = cv2.GaussianBlur(rng.random((H // 8, W // 8)).astype(np.float32), (0, 0), 3)
    noise = cv2.resize(noise, (W, H), interpolation=cv2.INTER_CUBIC)
    noise = (noise - noise.min()) / (noise.max() - noise.min())
    clouds = np.clip((noise - 0.55) * 3, 0, 1) * np.exp(-((ys - 330) / 160) ** 2)
    img = img * (1 - clouds[..., None] * 0.35) + hexrgb("#FFFFFF") * clouds[..., None] * 0.35
    img = land(img, horizon(650, 20, 0.006, 1.0), "#AFA3B5")
    img = land(img, horizon(700, 14, 0.009, 3.0), "#7C6E86", trees=7, tree_scale=1.0)
    return img


def baobab(img, x, base, scale, color):
    """Baobab : tronc large, quelques branches courtes et tordues."""
    canvas = np.zeros((H, W), np.uint8)
    top = int(base - 120 * scale)
    pts = np.array([[x - 22 * scale, base], [x - 14 * scale, top], [x + 14 * scale, top], [x + 22 * scale, base]], np.int32)
    cv2.fillPoly(canvas, [pts], 255, cv2.LINE_AA)
    for dx, dy in ((-60, -40), (-30, -70), (5, -85), (40, -65), (70, -35)):
        end = (int(x + dx * scale), int(top + dy * scale))
        cv2.line(canvas, (int(x), top + 6), end, 255, max(2, int(7 * scale)), cv2.LINE_AA)
        cv2.circle(canvas, end, max(2, int(9 * scale)), 255, -1, cv2.LINE_AA)
    a = (canvas / 255.0)[..., None]
    return img * (1 - a) + hexrgb(color) * a


def carbone_night():
    img = vertical([(0, "#050505"), (0.5, "#0B0B0D"), (0.62, "#1A1310"), (1, "#0A0A0A")])
    # lueur de ville à l'horizon
    img += np.exp(-((ys - 470) / 70) ** 2)[..., None] * hexrgb("#3A2410") * 0.8
    # route en perspective : bas-côtés et traînées de phares orange et blanches
    vx, vy = W * 0.5, 460
    trails = np.zeros((H, W, 3), np.float32)
    for x0, color, width in ((-200, "#F59E0B", 4), (180, "#F59E0B", 3), (520, "#FDE68A", 3), (900, "#FFFFFF", 3), (1480, "#F97316", 4)):
        canvas = np.zeros((H, W), np.uint8)
        cv2.line(canvas, (int(vx), vy), (x0, H), 255, width, cv2.LINE_AA)
        trails += cv2.GaussianBlur(canvas.astype(np.float32) / 255, (0, 0), 2.5)[..., None] * hexrgb(color)
    fade = np.clip((ys - vy) / (H - vy), 0, 1)[..., None]
    img = 255 - (255 - img) * (1 - np.clip(trails * fade / 255, 0, 1))
    road = np.abs(xs - vx) < (ys - vy) * 1.3
    img[(ys > vy) & road] *= 0.55
    return img


def carbone_day():
    img = vertical([(0, "#9CA3AF"), (0.45, "#D1D5DB"), (0.6, "#E5E7EB"), (1, "#B8BCC2")])
    vx, vy = W * 0.5, 470
    road = (ys > vy) & (np.abs(xs - vx) < (ys - vy) * 1.3)
    img[road] = img[road] * 0.75 + hexrgb("#6B7280") * 0.25
    canvas = np.zeros((H, W), np.uint8)
    for x0 in (int(vx - 330), int(vx + 330)):
        cv2.line(canvas, (int(vx), vy), (x0, H), 255, 3, cv2.LINE_AA)
    for k in range(6):  # tirets du milieu
        t0, t1 = 0.12 + k * 0.15, 0.18 + k * 0.15
        cv2.line(canvas, (int(vx), int(vy + (H - vy) * t0)), (int(vx), int(vy + (H - vy) * t1)), 255, 2 + k, cv2.LINE_AA)
    a = (canvas / 255.0)[..., None]
    return img * (1 - a * 0.8) + hexrgb("#F9FAFB") * a * 0.8


def harmattan_night():
    img = vertical([(0, "#0E0A12"), (0.5, "#1C1218"), (0.75, "#2B1A14"), (1, "#1A100B")])
    moon = np.exp(-(((xs - 980) / 60) ** 2 + ((ys - 190) / 60) ** 2))[..., None]
    halo = np.exp(-(((xs - 980) / 260) ** 2 + ((ys - 190) / 220) ** 2))[..., None]
    img = img + halo * hexrgb("#6B4A2E") * 0.6 + moon * hexrgb("#F6E7C8") * 0.9
    img = land(img, horizon(640, 18, 0.005, 2.0), "#120B07")
    for x, scale in ((240, 1.1), (620, 0.7), (1100, 0.9)):
        img = baobab(img, x, 650, scale, "#0B0705")
    return img


def harmattan_day():
    img = vertical([(0, "#C9A57A"), (0.4, "#E3C79F"), (0.7, "#F0DAB6"), (1, "#E6CBA0")])
    sun = np.exp(-(((xs - 900) / 90) ** 2 + ((ys - 230) / 90) ** 2))[..., None]
    haze = np.exp(-(((xs - 900) / 420) ** 2 + ((ys - 260) / 320) ** 2))[..., None]
    img = img * (1 - haze * 0.25) + hexrgb("#FFF1D6") * haze * 0.25 + sun * hexrgb("#FFF8E8") * 0.5
    img = land(img, horizon(650, 18, 0.005, 2.0), "#B48C62")
    for x, scale in ((240, 1.1), (620, 0.7), (1100, 0.9)):
        img = baobab(img, x, 660, scale, "#8A6A48")
    return img


def save(img, name):
    img = np.clip(img, 0, 255).astype(np.uint8)
    noise = rng.normal(0, 1.2, img.shape)  # léger grain contre les bandes du dégradé
    img = np.clip(img + noise, 0, 255).astype(np.uint8)
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img).save(OUT / name, quality=88, optimize=False)


if __name__ == "__main__":
    save(night(), "fond_aurore_nuit.jpg")
    save(dawn(), "fond_aurore_jour.jpg")
    save(carbone_night(), "fond_carbone_nuit.jpg")
    save(carbone_day(), "fond_carbone_jour.jpg")
    save(harmattan_night(), "fond_harmattan_nuit.jpg")
    save(harmattan_day(), "fond_harmattan_jour.jpg")
    print("Fonds des thèmes générés.")
