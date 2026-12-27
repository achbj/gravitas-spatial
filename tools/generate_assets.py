#!/usr/bin/env python3
"""Procedural OpenUSD (.usdz / .glb / .usd) 3D physics lab asset generator for Gravitas Spatial.

Uses the isolated pico-openusd-mesh OpenUSD 26.8 exporter to build 9 precisely dimensioned,
multi-material, floor-anchored (Y-up, base at y=0) rigid-body physics meshes:
  1. lab_table      - Brushed titanium & slate optical physics bench (2.20 x 0.76 x 1.24 m)
  2. steel_sphere   - High-density machined chrome cannonball (diameter 0.20 m, centered at y=0.10)
  3. oak_block      - Structural walnut/oak masonry block (0.28 x 0.16 x 0.16 m)
  4. slate_pillar   - Tall fluted basalt architectural column (0.12 x 0.34 x 0.12 m)
  5. timber_beam    - Horizontal bridge lintel beam with brass caps (0.58 x 0.08 x 0.14 m)
  6. domino_slab    - High-contrast cobalt & ivory domino tile with brass pips (0.055 x 0.34 x 0.17 m)
  7. elastic_cube   - High-restitution coral elastomer cube with corner bumpers (0.18 x 0.18 x 0.18 m)
  8. copper_core    - Heavy brushed copper & steel counterweight core (0.18 x 0.18 x 0.18 m)
  9. target_beacon  - Emerald glowing telemetry octahedron beacon
"""

from __future__ import annotations

import json
import math
import shutil
import subprocess
import sys
from pathlib import Path
from typing import Dict, List

PROJECT_ROOT = Path(__file__).resolve().parent.parent
SKILL_ROOT = Path.home() / ".gemini" / "config" / "plugins" / "pico-general-agentic-tools" / "skills" / "pico-openusd-mesh"
PREPARE_ENV = SKILL_ROOT / "scripts" / "prepare_env.py"
EXPORT_MESH = SKILL_ROOT / "scripts" / "export_mesh.py"
ASSETS_SRC = PROJECT_ROOT / "assets_src"
ANDROID_MODELS_DIR = PROJECT_ROOT / "app" / "src" / "main" / "assets" / "models"


class MeshBuilder:
    def __init__(self, name: str, materials: List[Dict]) -> None:
        self.name = name
        self.materials = materials
        self.meshes: List[Dict] = []

    def add_box(
        self,
        path: str,
        cx: float,
        cy: float,
        cz: float,
        sx: float,
        sy: float,
        sz: float,
        mat_idx: int,
    ) -> None:
        hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
        corners = [
            (-hx, -hy, -hz), (hx, -hy, -hz), (hx, hy, -hz), (-hx, hy, -hz),
            (-hx, -hy, hz), (hx, -hy, hz), (hx, hy, hz), (-hx, hy, hz),
        ]
        verts = [[round(cx + x, 5), round(cy + y, 5), round(cz + z, 5)] for (x, y, z) in corners]
        faces = [
            (4, 5, 6, 7),  # +Z
            (1, 0, 3, 2),  # -Z
            (5, 1, 2, 6),  # +X
            (0, 4, 7, 3),  # -X
            (7, 6, 2, 3),  # +Y
            (0, 1, 5, 4),  # -Y
        ]
        points: List[List[float]] = []
        tris: List[List[int]] = []
        mats: List[int] = []
        for a, b, c, d in faces:
            base = len(points)
            points.extend([verts[a], verts[b], verts[c], verts[d]])
            tris.append([base, base + 1, base + 2])
            tris.append([base, base + 2, base + 3])
            mats.extend([mat_idx, mat_idx])
        self.meshes.append({"path": path, "points": points, "triangles": tris, "materialIndices": mats})

    def add_cylinder(
        self,
        path: str,
        cx: float,
        y0: float,
        cz: float,
        r_bot: float,
        r_top: float,
        height: float,
        mat_idx: int,
        segments: int = 18,
    ) -> None:
        y1 = y0 + height
        points: List[List[float]] = []
        tris: List[List[int]] = []
        mats: List[int] = []
        for i in range(segments):
            a0 = 2.0 * math.pi * i / segments
            a1 = 2.0 * math.pi * ((i + 1) % segments) / segments
            c0, s0 = math.cos(a0), math.sin(a0)
            c1, s1 = math.cos(a1), math.sin(a1)
            b0 = [round(cx + r_bot * c0, 5), round(y0, 5), round(cz + r_bot * s0, 5)]
            b1 = [round(cx + r_bot * c1, 5), round(y0, 5), round(cz + r_bot * s1, 5)]
            t1 = [round(cx + r_top * c1, 5), round(y1, 5), round(cz + r_top * s1, 5)]
            t0 = [round(cx + r_top * c0, 5), round(y1, 5), round(cz + r_top * s0, 5)]
            base = len(points)
            points.extend([b0, b1, t1, t0])
            tris.extend([[base, base + 2, base + 1], [base, base + 3, base + 2]])
            mats.extend([mat_idx, mat_idx])
            # Top cap
            tc = [round(cx, 5), round(y1, 5), round(cz, 5)]
            base_t = len(points)
            points.extend([tc, t0, t1])
            tris.append([base_t, base_t + 2, base_t + 1])
            mats.append(mat_idx)
            # Bottom cap
            bc = [round(cx, 5), round(y0, 5), round(cz, 5)]
            base_b = len(points)
            points.extend([bc, b0, b1])
            tris.append([base_b, base_b + 1, base_b + 2])
            mats.append(mat_idx)
        self.meshes.append({"path": path, "points": points, "triangles": tris, "materialIndices": mats})

    def add_sphere(
        self,
        path: str,
        cx: float,
        cy: float,
        cz: float,
        radius: float,
        mat_idx: int,
        rings: int = 10,
        sectors: int = 18,
    ) -> None:
        points: List[List[float]] = []
        tris: List[List[int]] = []
        mats: List[int] = []
        grid: List[List[int]] = []
        for r in range(rings + 1):
            phi = math.pi * r / rings
            sin_p = math.sin(phi)
            cos_p = math.cos(phi)
            row: List[int] = []
            for s in range(sectors):
                theta = 2.0 * math.pi * s / sectors
                x = cx + radius * sin_p * math.cos(theta)
                y = cy + radius * cos_p
                z = cz + radius * sin_p * math.sin(theta)
                row.append(len(points))
                points.append([round(x, 5), round(y, 5), round(z, 5)])
            grid.append(row)
        for r in range(rings):
            for s in range(sectors):
                s_next = (s + 1) % sectors
                p00 = grid[r][s]
                p01 = grid[r][s_next]
                p10 = grid[r + 1][s]
                p11 = grid[r + 1][s_next]
                if r != 0:
                    tris.append([p00, p01, p11])
                    mats.append(mat_idx)
                if r != rings - 1:
                    tris.append([p00, p11, p10])
                    mats.append(mat_idx)
        self.meshes.append({"path": path, "points": points, "triangles": tris, "materialIndices": mats})

    def add_octahedron(
        self, path: str, cx: float, cy: float, cz: float, rx: float, ry: float, rz: float, mat_idx: int
    ) -> None:
        verts = [
            [cx, cy + ry, cz], [cx + rx, cy, cz], [cx, cy, cz - rz],
            [cx - rx, cy, cz], [cx, cy, cz + rz], [cx, cy - ry, cz],
        ]
        faces = [
            (0, 4, 1), (0, 1, 2), (0, 2, 3), (0, 3, 4),
            (5, 1, 4), (5, 2, 1), (5, 3, 2), (5, 4, 3),
        ]
        points: List[List[float]] = []
        tris: List[List[int]] = []
        mats: List[int] = []
        for a, b, c in faces:
            base = len(points)
            points.extend([[round(v, 5) for v in verts[idx]] for idx in (a, b, c)])
            tris.append([base, base + 1, base + 2])
            mats.append(mat_idx)
        self.meshes.append({"path": path, "points": points, "triangles": tris, "materialIndices": mats})

    def to_spec(self) -> Dict:
        return {"schemaVersion": 1, "name": self.name, "materials": self.materials, "meshes": self.meshes}


def build_lab_table() -> Dict:
    mb = MeshBuilder(
        "OpticalLabTable",
        [
            {"name": "ObsidianSlate", "baseColor": [0.13, 0.15, 0.19], "roughness": 0.45, "metallic": 0.25},
            {"name": "BrushedTitanium", "baseColor": [0.46, 0.49, 0.54], "roughness": 0.30, "metallic": 0.85},
            {"name": "CyanCalibration", "baseColor": [0.12, 0.72, 0.82], "roughness": 0.28, "metallic": 0.10},
        ],
    )
    # Main precision optical slab: 2.20m W x 0.06m H x 1.24m D, top surface exactly at y=0.76m
    mb.add_box("Top/OpticalSlab", 0.0, 0.73, 0.0, 2.20, 0.06, 1.24, 0)
    # Titanium edge rails
    mb.add_box("Top/FrontRail", 0.0, 0.73, 0.625, 2.22, 0.066, 0.018, 1)
    mb.add_box("Top/BackRail", 0.0, 0.73, -0.625, 2.22, 0.066, 0.018, 1)
    # Calibration meter grid lines inlaid on top (y=0.761)
    for x in (-0.80, -0.40, 0.0, 0.40, 0.80):
        mb.add_box(f"Grid/TickX_{int((x+1)*10)}", x, 0.761, 0.0, 0.010, 0.002, 1.12, 2)
    mb.add_box("Grid/CenterLineZ", 0.0, 0.761, 0.0, 2.04, 0.002, 0.010, 2)
    # 4 damped cylindrical laboratory legs from y=0.0 to y=0.70
    for ix, lx in enumerate((-0.94, 0.94)):
        for iz, lz in enumerate((-0.48, 0.48)):
            mb.add_cylinder(f"Legs/Post_{ix}_{iz}", lx, 0.04, lz, 0.042, 0.042, 0.66, 1, 14)
            mb.add_cylinder(f"Legs/Foot_{ix}_{iz}", lx, 0.0, lz, 0.072, 0.064, 0.04, 0, 14)
    # Lower structural stabilizer bar
    mb.add_box("Frame/CrossBrace", 0.0, 0.24, 0.0, 1.88, 0.045, 0.06, 1)
    return mb.to_spec()


def build_steel_sphere() -> Dict:
    mb = MeshBuilder(
        "SteelCannonball",
        [
            {"name": "MachinedChrome", "baseColor": [0.76, 0.79, 0.84], "roughness": 0.16, "metallic": 0.95},
            {"name": "HazardBand", "baseColor": [0.92, 0.34, 0.16], "roughness": 0.38, "metallic": 0.15},
        ],
    )
    # Centered at y=0.10 so bottom touches y=0.0 cleanly
    mb.add_sphere("Body/SteelCore", 0.0, 0.10, 0.0, 0.10, 0, rings=12, sectors=20)
    mb.add_cylinder("Body/EquatorRing", 0.0, 0.088, 0.0, 0.103, 0.103, 0.024, 1, 20)
    return mb.to_spec()


def build_oak_block() -> Dict:
    mb = MeshBuilder(
        "OakMasonryBlock",
        [
            {"name": "WarmOak", "baseColor": [0.64, 0.45, 0.26], "roughness": 0.48, "metallic": 0.0},
            {"name": "SteelTrim", "baseColor": [0.22, 0.25, 0.30], "roughness": 0.32, "metallic": 0.78},
        ],
    )
    mb.add_box("Block/Body", 0.0, 0.08, 0.0, 0.28, 0.16, 0.16, 0)
    mb.add_box("Block/BandL", -0.10, 0.08, 0.0, 0.018, 0.164, 0.164, 1)
    mb.add_box("Block/BandR", 0.10, 0.08, 0.0, 0.018, 0.164, 0.164, 1)
    return mb.to_spec()


def build_slate_pillar() -> Dict:
    mb = MeshBuilder(
        "SlatePillar",
        [
            {"name": "BasaltStone", "baseColor": [0.30, 0.34, 0.40], "roughness": 0.58, "metallic": 0.08},
            {"name": "WarmBrass", "baseColor": [0.80, 0.62, 0.26], "roughness": 0.25, "metallic": 0.88},
        ],
    )
    mb.add_box("Pillar/Base", 0.0, 0.02, 0.0, 0.13, 0.04, 0.13, 1)
    mb.add_box("Pillar/Shaft", 0.0, 0.17, 0.0, 0.105, 0.26, 0.105, 0)
    mb.add_box("Pillar/Cap", 0.0, 0.32, 0.0, 0.13, 0.04, 0.13, 1)
    return mb.to_spec()


def build_timber_beam() -> Dict:
    mb = MeshBuilder(
        "TimberLintelBeam",
        [
            {"name": "WalnutTimber", "baseColor": [0.42, 0.25, 0.14], "roughness": 0.44, "metallic": 0.0},
            {"name": "WarmBrass", "baseColor": [0.82, 0.64, 0.28], "roughness": 0.24, "metallic": 0.90},
        ],
    )
    mb.add_box("Beam/Span", 0.0, 0.04, 0.0, 0.58, 0.08, 0.14, 0)
    mb.add_box("Beam/EndCapL", -0.27, 0.04, 0.0, 0.042, 0.084, 0.144, 1)
    mb.add_box("Beam/EndCapR", 0.27, 0.04, 0.0, 0.042, 0.084, 0.144, 1)
    return mb.to_spec()


def build_domino_slab() -> Dict:
    mb = MeshBuilder(
        "DominoSlab",
        [
            {"name": "CobaltCeramic", "baseColor": [0.10, 0.28, 0.58], "roughness": 0.24, "metallic": 0.12},
            {"name": "IvoryInlay", "baseColor": [0.94, 0.92, 0.86], "roughness": 0.30, "metallic": 0.0},
            {"name": "GoldDivider", "baseColor": [0.85, 0.68, 0.24], "roughness": 0.22, "metallic": 0.90},
        ],
    )
    mb.add_box("Domino/Core", 0.0, 0.17, 0.0, 0.055, 0.34, 0.17, 0)
    mb.add_box("Domino/Divider", 0.0, 0.17, 0.0, 0.059, 0.014, 0.155, 2)
    mb.add_box("Domino/TopPip", 0.0, 0.255, 0.0, 0.060, 0.042, 0.042, 1)
    mb.add_box("Domino/BotPipA", 0.0, 0.085, -0.036, 0.060, 0.036, 0.036, 1)
    mb.add_box("Domino/BotPipB", 0.0, 0.085, 0.036, 0.060, 0.036, 0.036, 1)
    return mb.to_spec()


def build_elastic_cube() -> Dict:
    mb = MeshBuilder(
        "ElasticBounceCube",
        [
            {"name": "CoralElastomer", "baseColor": [0.94, 0.36, 0.18], "roughness": 0.35, "metallic": 0.0},
            {"name": "WhiteStripe", "baseColor": [0.95, 0.96, 0.98], "roughness": 0.40, "metallic": 0.0},
        ],
    )
    mb.add_box("Cube/Body", 0.0, 0.09, 0.0, 0.18, 0.18, 0.18, 0)
    mb.add_box("Cube/StripeX", 0.0, 0.09, 0.0, 0.186, 0.036, 0.186, 1)
    mb.add_box("Cube/StripeY", 0.0, 0.09, 0.0, 0.036, 0.186, 0.186, 1)
    return mb.to_spec()


def build_copper_core() -> Dict:
    mb = MeshBuilder(
        "CopperCounterweight",
        [
            {"name": "BrushedCopper", "baseColor": [0.78, 0.42, 0.22], "roughness": 0.24, "metallic": 0.90},
            {"name": "DarkSteel", "baseColor": [0.16, 0.18, 0.22], "roughness": 0.35, "metallic": 0.80},
        ],
    )
    mb.add_box("Core/Base", 0.0, 0.025, 0.0, 0.18, 0.05, 0.18, 1)
    mb.add_cylinder("Core/Weight", 0.0, 0.05, 0.0, 0.075, 0.068, 0.11, 0, 18)
    mb.add_box("Core/Handle", 0.0, 0.17, 0.0, 0.09, 0.024, 0.024, 1)
    return mb.to_spec()


def build_target_beacon() -> Dict:
    mb = MeshBuilder(
        "LabTelemetryBeacon",
        [
            {"name": "MintEmerald", "baseColor": [0.10, 0.82, 0.62], "roughness": 0.18, "metallic": 0.12},
            {"name": "ChromeRim", "baseColor": [0.85, 0.88, 0.92], "roughness": 0.20, "metallic": 0.90},
        ],
    )
    mb.add_octahedron("Beacon/Crystal", 0.0, 0.12, 0.0, 0.065, 0.095, 0.065, 0)
    mb.add_cylinder("Beacon/Ring", 0.0, 0.0, 0.0, 0.055, 0.025, 0.035, 1, 16)
    return mb.to_spec()


BUILDERS = {
    "lab_table": build_lab_table,
    "steel_sphere": build_steel_sphere,
    "oak_block": build_oak_block,
    "slate_pillar": build_slate_pillar,
    "timber_beam": build_timber_beam,
    "domino_slab": build_domino_slab,
    "elastic_cube": build_elastic_cube,
    "copper_core": build_copper_core,
    "target_beacon": build_target_beacon,
}


def resolve_openusd_python() -> str:
    # Reuse the cached OpenUSD 26.8 venv from roomcraft-spatial if present, otherwise prepare locally
    sibling = PROJECT_ROOT.parent / "roomcraft-spatial" / ".pico-cache" / "openusd"
    if sibling.exists():
        for py in sibling.glob("*/venv/bin/python"):
            if py.exists():
                return str(py)
    proc = subprocess.run(
        [sys.executable, str(PREPARE_ENV), "--workspace", str(PROJECT_ROOT)],
        capture_output=True,
        text=True,
        check=True,
    )
    info = json.loads(proc.stdout)
    if not info.get("ready"):
        raise RuntimeError(f"OpenUSD prepare_env failed: {info}")
    return str(info["interpreterPath"])


def main() -> int:
    ASSETS_SRC.mkdir(parents=True, exist_ok=True)
    ANDROID_MODELS_DIR.mkdir(parents=True, exist_ok=True)
    usd_python = resolve_openusd_python()
    print(f"Using OpenUSD Python: {usd_python}")

    manifest: List[Dict] = []
    for name, fn in BUILDERS.items():
        spec = fn()
        spec_dir = ASSETS_SRC / name
        spec_dir.mkdir(parents=True, exist_ok=True)
        spec_path = spec_dir / "mesh.json"
        spec_path.write_text(json.dumps(spec, indent=2), encoding="utf-8")

        out_dir = spec_dir / "out"
        proc = subprocess.run(
            [usd_python, str(EXPORT_MESH), "--spec", str(spec_path), "--output-dir", str(out_dir), "--name", name],
            capture_output=True,
            text=True,
            check=True,
        )
        receipt = json.loads(proc.stdout)
        if not receipt.get("ready"):
            raise RuntimeError(f"Export failed for {name}: {receipt}")
        usdz_src = out_dir / f"{name}.usdz"
        usdz_dst = ANDROID_MODELS_DIR / f"{name}.usdz"
        shutil.copy2(usdz_src, usdz_dst)
        manifest.append(
            {
                "name": name,
                "triangles": receipt.get("triangleCount"),
                "bounds": receipt.get("bounds"),
                "usdzBytes": usdz_dst.stat().st_size,
            }
        )
        print(f"  [OK] {name}.usdz ({usdz_dst.stat().st_size} bytes, {receipt.get('triangleCount')} tris)")

    (ASSETS_SRC / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Generated {len(manifest)} OpenUSD .usdz physics assets into {ANDROID_MODELS_DIR}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
