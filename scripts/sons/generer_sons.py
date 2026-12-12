#!/usr/bin/env python3
"""Fabrique les signaux de Vera (v0.16) : sons de synthèse originaux, sans aucun son de marque.

Chaque signal est une suite de notes douces (sinus + un peu d'harmonique, attaque courte et
extinction exponentielle). Sortie : OGG Vorbis mono 44,1 kHz dans app/src/main/res/raw.
Usage : python3 scripts/sons/generer_sons.py (numpy et ffmpeg avec libvorbis requis).
"""
import pathlib
import subprocess
import tempfile
import wave

import numpy as np

RATE = 44_100
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/res/raw"


def note(freq, ms, decay=6.0, bright=0.18, shape="sine"):
    t = np.arange(int(RATE * ms / 1000)) / RATE
    if shape == "triangle":
        base = 2 / np.pi * np.arcsin(np.sin(2 * np.pi * freq * t))
    else:
        base = np.sin(2 * np.pi * freq * t)
    tone = base + bright * np.sin(2 * np.pi * 2 * freq * t) + 0.06 * np.sin(2 * np.pi * 3 * freq * t)
    attack = np.minimum(1.0, t / 0.006)
    release = np.exp(-decay * t / (ms / 1000))
    tail = np.minimum(1.0, (t[-1] - t) / 0.008 + 1e-9)
    return tone * attack * release * tail


def silence(ms):
    return np.zeros(int(RATE * ms / 1000))


def overlap(*parts, step_ms):
    """Notes qui se chevauchent : chacune démarre [step_ms] après la précédente."""
    step = int(RATE * step_ms / 1000)
    total = step * (len(parts) - 1) + max(len(p) for p in parts)
    out = np.zeros(total)
    for i, p in enumerate(parts):
        out[i * step:i * step + len(p)] += p
    return out


SIGNALS = {
    # Ouverture : deux notes montantes (mi, si), 180 ms
    "vera_ouverture": lambda: overlap(note(659.3, 120), note(987.8, 120), step_ms=60),
    # À toi : une note douce, plus basse, 90 ms
    "vera_a_toi": lambda: note(523.3, 90, decay=5.0, bright=0.08),
    # Pas compris : deux notes descendantes, 160 ms
    "vera_pas_compris": lambda: overlap(note(493.9, 100), note(392.0, 100), step_ms=60),
    # Fin : trois notes descendantes, 250 ms
    "vera_fin": lambda: overlap(note(987.8, 110), note(784.0, 110), note(659.3, 130), step_ms=60),
    # Alerte de vitesse : signal net et présent, 300 ms, jamais utilisé ailleurs
    "vera_alerte": lambda: np.concatenate([
        note(1046.5, 120, decay=2.0, bright=0.35, shape="triangle"),
        silence(60),
        note(1046.5, 120, decay=2.0, bright=0.35, shape="triangle"),
    ]),
    # Rappel : carillon de deux notes, 300 ms
    "vera_rappel": lambda: overlap(note(1046.5, 220, decay=4.0), note(784.0, 220, decay=4.0), step_ms=80),
    # Problème véhicule : note grave répétée deux fois, 350 ms
    "vera_probleme": lambda: np.concatenate([
        note(261.6, 150, decay=3.0, bright=0.3),
        silence(50),
        note(261.6, 150, decay=3.0, bright=0.3),
    ]),
    # v0.69, écran « Téléphones associés » (maquette 11) : association faite, quatre notes montantes, 360 ms
    "vera_associe": lambda: overlap(note(523.3, 120), note(659.3, 120), note(784.0, 120), note(1046.5, 180),
                                    step_ms=60),
    # Code expiré ou association refusée : deux notes graves descendantes (triangle), 260 ms
    "vera_refus": lambda: overlap(note(329.6, 150, shape="triangle"), note(261.6, 160, shape="triangle"),
                                  step_ms=100),
    # Fenêtre de confirmation (« Retirer ? ») : deux notes douces montantes (triangle), 180 ms
    "vera_feuille": lambda: overlap(note(392.0, 110, shape="triangle", bright=0.1),
                                    note(523.3, 120, shape="triangle", bright=0.1), step_ms=60),
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, build in SIGNALS.items():
        samples = build()
        samples = samples / np.max(np.abs(samples)) * 0.9
        pcm = (samples * 32767).astype(np.int16)
        with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
            with wave.open(tmp.name, "wb") as wav:
                wav.setnchannels(1)
                wav.setsampwidth(2)
                wav.setframerate(RATE)
                wav.writeframes(pcm.tobytes())
            target = OUT / f"{name}.ogg"
            subprocess.run(
                ["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "4",
                 "-map_metadata", "-1", str(target)],
                check=True,
            )
        print(f"{target.name} : {len(pcm) * 1000 // RATE} ms, {target.stat().st_size} octets")


if __name__ == "__main__":
    main()
