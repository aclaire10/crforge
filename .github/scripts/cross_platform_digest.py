"""Plays a fixed set of Ladder battles and writes one SHA-256 digest of everything they produced.

Run on each operating system of the cross-platform workflow; the compare job then requires the
digests to be equal. The actions are chosen by an integer hash of (step, environment, seat) over
each seat's open actions, so nothing here depends on floating point or on a platform's random
generator. Every step's observations, masks, rewards, dones and infos are hashed as the bytes the
JVM wrote, in little-endian order, so any difference in the battles changes the digest.

Usage: python cross_platform_digest.py --install <env install> --tables <tables> --out <json>
"""

from __future__ import annotations

import argparse
import hashlib
import json
import platform
import sys
from pathlib import Path

import numpy as np

from crforge_env.bench import BLUE, RED
from crforge_env.vector import VectorBattle

MASK64 = (1 << 64) - 1


def mix(x: int) -> int:
    """splitmix64's finaliser: a well-spread 64-bit integer hash."""
    x = (x + 0x9E3779B97F4A7C15) & MASK64
    x = ((x ^ (x >> 30)) * 0xBF58476D1CE4E5B9) & MASK64
    x = ((x ^ (x >> 27)) * 0x94D049BB133111EB) & MASK64
    return x ^ (x >> 31)


def choose(masks: np.ndarray, step: int) -> np.ndarray:
    """One action per seat: the wait (0) on 7 decisions in 10, else an open play picked by hash."""
    count = masks.shape[0]
    actions = np.zeros((count, 2), dtype=np.int32)
    for env in range(count):
        for seat in range(2):
            h = mix((step << 32) ^ (env << 1) ^ seat)
            if h % 10 >= 3:
                continue
            open_plays = np.flatnonzero(masks[env, seat, 1:]) + 1
            if open_plays.size:
                actions[env, seat] = int(open_plays[(h >> 8) % open_plays.size])
    return actions


def le_bytes(a: np.ndarray) -> bytes:
    return np.ascontiguousarray(a, dtype=a.dtype.newbyteorder("<")).tobytes()


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--install", required=True)
    p.add_argument("--tables", required=True)
    p.add_argument("--out", required=True)
    p.add_argument("--count", type=int, default=64)
    p.add_argument("--threads", type=int, default=2)
    p.add_argument("--steps", type=int, default=3000)
    p.add_argument("--checkpoint", type=int, default=250)
    args = p.parse_args(argv)

    total = hashlib.sha256()
    checkpoints: dict[str, str] = {}
    episodes = 0
    with VectorBattle(args.count, args.threads, install=args.install, tables=args.tables) as v:
        v.reset(list(range(1, args.count + 1)), BLUE, RED)
        for step in range(1, args.steps + 1):
            v.step(choose(v.masks, step))
            for a in (v.observations, v.masks, v.rewards, v.dones, v.infos):
                total.update(le_bytes(a))
            episodes += int(v.dones.sum())
            if step % args.checkpoint == 0:
                checkpoints[str(step)] = total.hexdigest()
        result = {
            "digest": total.hexdigest(),
            "checkpoints": checkpoints,
            "episodes_finished": episodes,
            "count": args.count,
            "threads": args.threads,
            "steps": args.steps,
            "data_version": v.data_version,
            "content_sha": v.content_sha,
            "vocabulary_hash": v.vocabulary_hash,
            "platform": f"{platform.system()} {platform.machine()}",
            "python": sys.version.split()[0],
        }
    Path(args.out).write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
