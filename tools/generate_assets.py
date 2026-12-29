#!/usr/bin/env python3
"""Studio-Grade Textured PBR OpenUSD (.usdz) Asset Pipeline for Gravitas Spatial v2.0.

Uses OpenUSD 26.8 (pxr.Usd / UsdGeom / UsdShade / UsdUtils) + deterministic procedural
256x256 PBR PNG texture generation (ashlar basalt stonework, brushed riveted gunmetal,
walnut timber grain, industrial chevron shock elastomer, laser-etched slate optical deck)
to package 10 UV-mapped, beveled, multi-material .usdz assets:

  1. lab_table       - Aerospace optical physics testbed (2.40 x 0.76 x 1.32 m) + laser grid
  2. rail_cannon     - Articulated brass & gunmetal electromagnetic rail-cannon + cyan coils
  3. trajectory_dot  - Glowing emissive cyan kinematic arc preview node
  4. steel_sphere    - Forged chrome 8 kg impact projectile with glowing plasma hazard band
  5. stone_pier      - Fluted beveled ashlar basalt masonry pier (0.20 x 0.32 x 0.24 m)
  6. steel_girder    - True I-beam riveted gunmetal bridge girder (0.66 x 0.09 x 0.22 m)
  7. walnut_block    - Heavy beveled walnut & forged-iron ballast block (0.26 x 0.16 x 0.24 m)
  8. shock_bumper    - Industrial chevron honeycomb elastomer shock bumper (0.18 x 0.26 x 0.24 m)
  9. reactor_core    - Brushed copper containment cage with glowing sapphire energy core (0.20 x 0.22 x 0.20 m)
 10. domino_monolith - Beveled obsidian-cobalt ceramic domino with brass trim & ivory pips
"""

from __future__ import annotations

import json
import math
import os
import shutil
import struct
import subprocess
import sys
import zlib
from pathlib import Path
from typing import Dict, List, Optional, Tuple

PROJECT_ROOT = Path(__file__).resolve().parent.parent
SKILL_ROOT = Path.home() / ".gemini" / "config" / "plugins" / "pico-general-agentic-tools" / "skills" / "pico-openusd-mesh"
PREPARE_ENV = SKILL_ROOT / "scripts" / "prepare_env.py"
ASSETS_SRC = PROJECT_ROOT / "assets_src_v2"
ANDROID_MODELS_DIR = PROJECT_ROOT / "app" / "src" / "main" / "assets" / "models"


def resolve_openusd_python() -> str:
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


# Re-exec inside the isolated OpenUSD 26.8 venv so pxr is directly importable!
if "--in-usd-venv" not in sys.argv:
    usd_py = resolve_openusd_python()
    res = subprocess.run([usd_py, __file__, "--in-usd-venv"], check=False)
    raise SystemExit(res.returncode)

from pxr import Gf, Sdf, Usd, UsdGeom, UsdShade, UsdUtils, Vt  # noqa: E402


# ---------- Pure-Python Fast Procedural PBR PNG Generator ----------

def write_png_rgb(path: Path, width: int, height: int, rgb_bytes: bytes) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    stride = width * 3
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # Filter type 0 (None)
        raw.extend(rgb_bytes[y * stride : (y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def hash_noise(x: int, y: int) -> float:
    n = (x * 374761393 + y * 668265263) ^ ((x * 1274126177) >> 13)
    n = (n * (n * n * 15731 + 789221) + 1376312589) & 0x7FFFFFFF
    return (n % 1000) / 1000.0


def clamp_byte(v: float) -> int:
    return max(0, min(255, int(v)))


def gen_stone_texture(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    idx = 0
    for y in range(size):
        row = y // 64
        mortar_y = (y % 64) < 4 or (y % 64) > 61
        offset = (row % 2) * 64
        for x in range(size):
            bx = (x + offset) % 128
            mortar_x = bx < 4 or bx > 125
            n1 = hash_noise(x // 2, y // 2)
            n2 = hash_noise(x // 6, y // 6)
            grain = (n1 * 0.5 + n2 * 0.5 - 0.5) * 28.0
            bevel = 1.0
            if not mortar_y and not mortar_x:
                if (y % 64) < 8 or bx < 8:
                    bevel = 1.12
                elif (y % 64) > 57 or bx > 120:
                    bevel = 0.86
            if mortar_y or mortar_x:
                r, g, b = 46 + grain * 0.4, 52 + grain * 0.4, 62 + grain * 0.4
            else:
                # Warm architectural travertine-basalt tone
                block_tint = (hash_noise(row, (x + offset) // 128) - 0.5) * 18.0
                r = (118 + block_tint + grain) * bevel
                g = (124 + block_tint + grain) * bevel
                b = (134 + block_tint + grain) * bevel
            buf[idx] = clamp_byte(r)
            buf[idx + 1] = clamp_byte(g)
            buf[idx + 2] = clamp_byte(b)
            idx += 3
    write_png_rgb(path, size, size, bytes(buf))


def gen_steel_riveted_texture(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    idx = 0
    for y in range(size):
        streak = (hash_noise(0, y) - 0.5) * 14.0
        for x in range(size):
            fine = (hash_noise(x // 4, y) - 0.5) * 10.0
            base_r, base_g, base_b = 112 + streak + fine, 120 + streak + fine, 134 + streak + fine
            # Panel seam lines
            if x % 64 < 2 or y % 64 < 2:
                base_r *= 0.65
                base_g *= 0.65
                base_b *= 0.68
            # Rivets along edges
            rx, ry = (x % 64) - 10, (y % 32) - 16
            if rx * rx + ry * ry < 14:
                base_r += 42
                base_g += 44
                base_b += 48
            elif rx * rx + ry * ry < 22:
                base_r *= 0.72
                base_g *= 0.72
                base_b *= 0.75
            buf[idx] = clamp_byte(base_r)
            buf[idx + 1] = clamp_byte(base_g)
            buf[idx + 2] = clamp_byte(base_b)
            idx += 3
    write_png_rgb(path, size, size, bytes(buf))


def gen_walnut_texture(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    idx = 0
    for y in range(size):
        for x in range(size):
            u = x / size
            v = y / size
            wave = math.sin((v * 24.0 + math.sin(u * 6.283) * 0.9) * math.pi)
            ring = 0.5 + 0.5 * wave
            grain = (hash_noise(x // 2, y // 4) - 0.5) * 16.0
            r = 104 + ring * 52 + grain
            g = 64 + ring * 36 + grain * 0.7
            b = 36 + ring * 20 + grain * 0.5
            buf[idx] = clamp_byte(r)
            buf[idx + 1] = clamp_byte(g)
            buf[idx + 2] = clamp_byte(b)
            idx += 3
    write_png_rgb(path, size, size, bytes(buf))


def gen_chevron_elastomer_texture(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    idx = 0
    for y in range(size):
        for x in range(size):
            # Industrial safety amber-coral & obsidian diagonal chevron stripes + micro honeycomb
            diag = ((x + y) // 28) % 2
            honey = 1.0 if ((x % 12 < 10) and (y % 12 < 10)) else 0.78
            if diag == 0:
                r, g, b = 242 * honey, 108 * honey, 42 * honey
            else:
                r, g, b = 34 * honey, 38 * honey, 46 * honey
            buf[idx] = clamp_byte(r)
            buf[idx + 1] = clamp_byte(g)
            buf[idx + 2] = clamp_byte(b)
            idx += 3
    write_png_rgb(path, size, size, bytes(buf))


def gen_optical_deck_texture(path: Path, size: int = 512) -> None:
    buf = bytearray(size * size * 3)
    idx = 0
    cx, cy = size * 0.58, size * 0.50
    for y in range(size):
        for x in range(size):
            n = (hash_noise(x // 2, y // 2) - 0.5) * 8.0
            r, g, b = 28 + n, 33 + n, 43 + n
            # Fine dark-teal measurement grid
            major = (x % 64 < 3) or (y % 64 < 3)
            minor = (x % 16 == 0) or (y % 16 == 0)
            dist = math.hypot(x - cx, y - cy)
            ring = abs(dist - 92.0) < 2.8 or abs(dist - 142.0) < 2.2
            cross = (abs(x - cx) < 2.0 and dist < 150) or (abs(y - cy) < 2.0 and dist < 150)
            if ring or cross:
                r, g, b = 36, 214, 240
            elif major:
                r, g, b = 34, 148, 174
            elif minor:
                r, g, b = 38, 56, 70
            # Outer perimeter safety bezel
            if x < 12 or x > size - 13 or y < 12 or y > size - 13:
                r, g, b = 76, 86, 102
            buf[idx] = clamp_byte(r)
            buf[idx + 1] = clamp_byte(g)
            buf[idx + 2] = clamp_byte(b)
            idx += 3
    write_png_rgb(path, size, size, bytes(buf))


# ---------- UV-Mapped Beveled 3D Mesh Builder -> OpenUSD .usdz ----------

class PbrUsdAssetBuilder:
    def __init__(self, name: str) -> None:
        self.name = name
        self.materials: Dict[str, Dict] = {}
        self.parts: List[Dict] = []

    def add_material(
        self,
        mat_name: str,
        color: Tuple[float, float, float],
        roughness: float = 0.45,
        metallic: float = 0.0,
        emissive: Optional[Tuple[float, float, float]] = None,
        texture_src: Optional[Path] = None,
    ) -> None:
        self.materials[mat_name] = {
            "color": color,
            "roughness": roughness,
            "metallic": metallic,
            "emissive": emissive,
            "texture_src": texture_src,
        }

    def add_beveled_box(
        self,
        part_name: str,
        cx: float,
        cy: float,
        cz: float,
        sx: float,
        sy: float,
        sz: float,
        mat_name: str,
        bevel: float = 0.008,
        uv_scale: float = 2.0,
    ) -> None:
        """Builds a chamfered architectural prism (inset cap faces + 12 beveled edges) for realistic specular catchlights."""
        b = min(bevel, sx * 0.16, sy * 0.16, sz * 0.16)
        hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
        ix, iy, iz = hx - b, hy - b, hz - b

        points: List[Tuple[float, float, float]] = []
        uvs: List[Tuple[float, float]] = []
        counts: List[int] = []
        indices: List[int] = []

        def emit_quad(p0, p1, p2, p3, u0, u1, u2, u3):
            base = len(points)
            for p in (p0, p1, p2, p3):
                points.append((round(cx + p[0], 5), round(cy + p[1], 5), round(cz + p[2], 5)))
            uvs.extend([u0, u1, u2, u3])
            counts.extend([3, 3])
            indices.extend([base, base + 1, base + 2, base, base + 2, base + 3])

        # 6 main inset faces with clean planar UVs
        u_x, u_y, u_z = sx * uv_scale, sy * uv_scale, sz * uv_scale
        # +Z front
        emit_quad((-ix, -iy, hz), (ix, -iy, hz), (ix, iy, hz), (-ix, iy, hz), (0, 0), (u_x, 0), (u_x, u_y), (0, u_y))
        # -Z back
        emit_quad((ix, -iy, -hz), (-ix, -iy, -hz), (-ix, iy, -hz), (ix, iy, -hz), (0, 0), (u_x, 0), (u_x, u_y), (0, u_y))
        # +X right
        emit_quad((hx, -iy, iz), (hx, -iy, -iz), (hx, iy, -iz), (hx, iy, iz), (0, 0), (u_z, 0), (u_z, u_y), (0, u_y))
        # -X left
        emit_quad((-hx, -iy, -iz), (-hx, -iy, iz), (-hx, iy, iz), (-hx, iy, -iz), (0, 0), (u_z, 0), (u_z, u_y), (0, u_y))
        # +Y top
        emit_quad((-ix, hy, iz), (ix, hy, iz), (ix, hy, -iz), (-ix, hy, -iz), (0, 0), (u_x, 0), (u_x, u_z), (0, u_z))
        # -Y bottom
        emit_quad((-ix, -hy, -iz), (ix, -hy, -iz), (ix, -hy, iz), (-ix, -hy, iz), (0, 0), (u_x, 0), (u_x, u_z), (0, u_z))

        # 12 chamfered edge strips
        bs = b * uv_scale
        # Top 4 edges
        emit_quad((-ix, iy, hz), (ix, iy, hz), (ix, hy, iz), (-ix, hy, iz), (0, 0), (u_x, 0), (u_x, bs), (0, bs))
        emit_quad((ix, iy, -hz), (-ix, iy, -hz), (-ix, hy, -iz), (ix, hy, -iz), (0, 0), (u_x, 0), (u_x, bs), (0, bs))
        emit_quad((hx, iy, iz), (hx, iy, -iz), (ix, hy, -iz), (ix, hy, iz), (0, 0), (u_z, 0), (u_z, bs), (0, bs))
        emit_quad((-hx, iy, -iz), (-hx, iy, iz), (-ix, hy, iz), (-ix, hy, -iz), (0, 0), (u_z, 0), (u_z, bs), (0, bs))
        # Bottom 4 edges
        emit_quad((-ix, -hy, iz), (ix, -hy, iz), (ix, -iy, hz), (-ix, -iy, hz), (0, 0), (u_x, 0), (u_x, bs), (0, bs))
        emit_quad((ix, -hy, -iz), (-ix, -hy, -iz), (-ix, -iy, -hz), (ix, -iy, -hz), (0, 0), (u_x, 0), (u_x, bs), (0, bs))
        emit_quad((ix, -hy, iz), (ix, -hy, -iz), (hx, -iy, -iz), (hx, -iy, iz), (0, 0), (u_z, 0), (u_z, bs), (0, bs))
        emit_quad((-ix, -hy, -iz), (-ix, -hy, iz), (-hx, -iy, iz), (-hx, -iy, -iz), (0, 0), (u_z, 0), (u_z, bs), (0, bs))
        # Vertical 4 edges
        emit_quad((ix, -iy, hz), (hx, -iy, iz), (hx, iy, iz), (ix, iy, hz), (0, 0), (bs, 0), (bs, u_y), (0, u_y))
        emit_quad((hx, -iy, -iz), (ix, -iy, -hz), (ix, iy, -hz), (hx, iy, -iz), (0, 0), (bs, 0), (bs, u_y), (0, u_y))
        emit_quad((-ix, -iy, -hz), (-hx, -iy, -iz), (-hx, iy, -iz), (-ix, iy, -hz), (0, 0), (bs, 0), (bs, u_y), (0, u_y))
        emit_quad((-hx, -iy, iz), (-ix, -iy, hz), (-ix, iy, hz), (-hx, iy, iz), (0, 0), (bs, 0), (bs, u_y), (0, u_y))

        # 8 corner triangles
        def emit_tri(p0, p1, p2):
            base = len(points)
            for p in (p0, p1, p2):
                points.append((round(cx + p[0], 5), round(cy + p[1], 5), round(cz + p[2], 5)))
            uvs.extend([(0, 0), (bs, 0), (0, bs)])
            counts.append(3)
            indices.extend([base, base + 1, base + 2])

        emit_tri((ix, iy, hz), (hx, iy, iz), (ix, hy, iz))
        emit_tri((hx, iy, -iz), (ix, iy, -hz), (ix, hy, -iz))
        emit_tri((-ix, iy, -hz), (-hx, iy, -iz), (-ix, hy, -iz))
        emit_tri((-hx, iy, iz), (-ix, iy, hz), (-ix, hy, iz))
        emit_tri((hx, -iy, iz), (ix, -iy, hz), (ix, -hy, iz))
        emit_tri((ix, -iy, -hz), (hx, -iy, -iz), (ix, -hy, -iz))
        emit_tri((-hx, -iy, -iz), (-ix, -iy, -hz), (-ix, -hy, -iz))
        emit_tri((-ix, -iy, hz), (-hx, -iy, iz), (-ix, -hy, iz))

        self.parts.append({"name": part_name, "mat": mat_name, "points": points, "uvs": uvs, "counts": counts, "indices": indices})

    def add_cylinder(
        self,
        part_name: str,
        cx: float,
        y0: float,
        cz: float,
        r_bot: float,
        r_top: float,
        height: float,
        mat_name: str,
        segments: int = 24,
        axis: str = "y",
    ) -> None:
        points: List[Tuple[float, float, float]] = []
        uvs: List[Tuple[float, float]] = []
        counts: List[int] = []
        indices: List[int] = []

        def to_world(u: float, v: float, w: float) -> Tuple[float, float, float]:
            if axis == "x":
                return (round(cx + w, 5), round(y0 + u, 5), round(cz + v, 5))
            if axis == "z":
                return (round(cx + u, 5), round(y0 + v, 5), round(cz + w, 5))
            return (round(cx + u, 5), round(y0 + w, 5), round(cz + v, 5))

        for i in range(segments):
            a0 = 2.0 * math.pi * i / segments
            a1 = 2.0 * math.pi * ((i + 1) % segments) / segments
            c0, s0 = math.cos(a0), math.sin(a0)
            c1, s1 = math.cos(a1), math.sin(a1)
            u0, u1 = i / segments, (i + 1) / segments
            b0 = to_world(r_bot * c0, r_bot * s0, 0.0)
            b1 = to_world(r_bot * c1, r_bot * s1, 0.0)
            t1 = to_world(r_top * c1, r_top * s1, height)
            t0 = to_world(r_top * c0, r_top * s0, height)
            base = len(points)
            points.extend([b0, b1, t1, t0])
            uvs.extend([(u0, 0.0), (u1, 0.0), (u1, 1.0), (u0, 1.0)])
            counts.extend([3, 3])
            indices.extend([base, base + 2, base + 1, base, base + 3, base + 2])
            # Caps
            tc = to_world(0.0, 0.0, height)
            base_t = len(points)
            points.extend([tc, t0, t1])
            uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1)])
            counts.append(3)
            indices.extend([base_t, base_t + 2, base_t + 1])

            bc = to_world(0.0, 0.0, 0.0)
            base_b = len(points)
            points.extend([bc, b0, b1])
            uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1)])
            counts.append(3)
            indices.extend([base_b, base_b + 1, base_b + 2])

        self.parts.append({"name": part_name, "mat": mat_name, "points": points, "uvs": uvs, "counts": counts, "indices": indices})

    def add_sphere(
        self,
        part_name: str,
        cx: float,
        cy: float,
        cz: float,
        radius: float,
        mat_name: str,
        rings: int = 16,
        sectors: int = 24,
    ) -> None:
        points: List[Tuple[float, float, float]] = []
        uvs: List[Tuple[float, float]] = []
        counts: List[int] = []
        indices: List[int] = []
        for r in range(rings):
            p0 = math.pi * r / rings
            p1 = math.pi * (r + 1) / rings
            v0, v1 = r / rings, (r + 1) / rings
            for s in range(sectors):
                t0 = 2.0 * math.pi * s / sectors
                t1 = 2.0 * math.pi * (s + 1) / sectors
                u0, u1 = s / sectors, (s + 1) / sectors

                def pt(phi, th):
                    return (
                        round(cx + radius * math.sin(phi) * math.cos(th), 5),
                        round(cy + radius * math.cos(phi), 5),
                        round(cz + radius * math.sin(phi) * math.sin(th), 5),
                    )

                a, b, c, d = pt(p0, t0), pt(p0, t1), pt(p1, t1), pt(p1, t0)
                if r != 0:
                    base = len(points)
                    points.extend([a, b, c])
                    uvs.extend([(u0, v0), (u1, v0), (u1, v1)])
                    counts.append(3)
                    indices.extend([base, base + 1, base + 2])
                if r != rings - 1:
                    base = len(points)
                    points.extend([a, c, d])
                    uvs.extend([(u0, v0), (u1, v1), (u0, v1)])
                    counts.append(3)
                    indices.extend([base, base + 1, base + 2])

        self.parts.append({"name": part_name, "mat": mat_name, "points": points, "uvs": uvs, "counts": counts, "indices": indices})

    def export_usdz(self, work_dir: Path, dst_usdz: Path) -> Dict:
        work_dir.mkdir(parents=True, exist_ok=True)
        usda_path = work_dir / f"{self.name}.usda"
        if usda_path.exists():
            usda_path.unlink()

        stage = Usd.Stage.CreateNew(str(usda_path))
        UsdGeom.SetStageUpAxis(stage, UsdGeom.Tokens.y)
        UsdGeom.SetStageMetersPerUnit(stage, 1.0)

        root = UsdGeom.Xform.Define(stage, f"/{self.name}")
        stage.SetDefaultPrim(root.GetPrim())

        mat_scope = UsdGeom.Scope.Define(stage, f"/{self.name}/Materials")
        bound_mats: Dict[str, UsdShade.Material] = {}

        for mname, cfg in self.materials.items():
            mat = UsdShade.Material.Define(stage, f"{mat_scope.GetPath()}/{mname}")
            shader = UsdShade.Shader.Define(stage, f"{mat.GetPath()}/PreviewSurface")
            shader.CreateIdAttr("UsdPreviewSurface")
            shader.CreateInput("roughness", Sdf.ValueTypeNames.Float).Set(float(cfg["roughness"]))
            shader.CreateInput("metallic", Sdf.ValueTypeNames.Float).Set(float(cfg["metallic"]))
            if cfg.get("emissive"):
                em = cfg["emissive"]
                shader.CreateInput("emissiveColor", Sdf.ValueTypeNames.Color3f).Set(Gf.Vec3f(em[0], em[1], em[2]))

            tex_src: Optional[Path] = cfg.get("texture_src")
            if tex_src and tex_src.exists():
                local_tex_name = f"{mname}.png"
                shutil.copy2(tex_src, work_dir / local_tex_name)
                st_reader = UsdShade.Shader.Define(stage, f"{mat.GetPath()}/StReader")
                st_reader.CreateIdAttr("UsdPrimvarReader_float2")
                st_reader.CreateInput("varname", Sdf.ValueTypeNames.Token).Set("st")
                tex_shader = UsdShade.Shader.Define(stage, f"{mat.GetPath()}/DiffuseTex")
                tex_shader.CreateIdAttr("UsdUVTexture")
                tex_shader.CreateInput("file", Sdf.ValueTypeNames.Asset).Set(Sdf.AssetPath(f"./{local_tex_name}"))
                tex_shader.CreateInput("sourceColorSpace", Sdf.ValueTypeNames.Token).Set("sRGB")
                tex_shader.CreateInput("wrapS", Sdf.ValueTypeNames.Token).Set("repeat")
                tex_shader.CreateInput("wrapT", Sdf.ValueTypeNames.Token).Set("repeat")
                tex_shader.CreateInput("st", Sdf.ValueTypeNames.Float2).ConnectToSource(st_reader.ConnectableAPI(), "result")
                shader.CreateInput("diffuseColor", Sdf.ValueTypeNames.Color3f).ConnectToSource(tex_shader.ConnectableAPI(), "rgb")
            else:
                col = cfg["color"]
                shader.CreateInput("diffuseColor", Sdf.ValueTypeNames.Color3f).Set(Gf.Vec3f(col[0], col[1], col[2]))

            mat.CreateSurfaceOutput().ConnectToSource(shader.ConnectableAPI(), "surface")
            bound_mats[mname] = mat

        total_tris = 0
        for part in self.parts:
            mesh = UsdGeom.Mesh.Define(stage, f"/{self.name}/{part['name']}")
            pts = [Gf.Vec3f(*p) for p in part["points"]]
            mesh.CreatePointsAttr(Vt.Vec3fArray(pts))
            mesh.CreateFaceVertexCountsAttr(Vt.IntArray(part["counts"]))
            mesh.CreateFaceVertexIndicesAttr(Vt.IntArray(part["indices"]))
            mesh.CreateSubdivisionSchemeAttr(UsdGeom.Tokens.none)

            # Face-varying UVs
            uv_arr = [Gf.Vec2f(*part["uvs"][idx]) for idx in part["indices"]]
            pv_api = UsdGeom.PrimvarsAPI(mesh)
            st_pv = pv_api.CreatePrimvar("st", Sdf.ValueTypeNames.TexCoord2fArray, UsdGeom.Tokens.faceVarying)
            st_pv.Set(Vt.Vec2fArray(uv_arr))

            # Explicit triangle normals for crisp specular bevel shading
            normals = []
            idxs = part["indices"]
            for i in range(0, len(idxs), 3):
                p0, p1, p2 = pts[idxs[i]], pts[idxs[i + 1]], pts[idxs[i + 2]]
                e1 = p1 - p0
                e2 = p2 - p0
                n = Gf.Cross(e1, e2)
                n_len = n.GetLength()
                n_unit = n / n_len if n_len > 1e-7 else Gf.Vec3f(0, 1, 0)
                normals.extend([n_unit, n_unit, n_unit])
            mesh.CreateNormalsAttr(Vt.Vec3fArray(normals))
            mesh.SetNormalsInterpolation(UsdGeom.Tokens.faceVarying)

            UsdShade.MaterialBindingAPI(mesh).Bind(bound_mats[part["mat"]])
            total_tris += len(part["counts"])

        stage.GetRootLayer().Save()

        dst_usdz.parent.mkdir(parents=True, exist_ok=True)
        if dst_usdz.exists():
            dst_usdz.unlink()
        ok = UsdUtils.CreateNewUsdzPackage(Sdf.AssetPath(str(usda_path)), str(dst_usdz))
        if not ok or not dst_usdz.exists():
            raise RuntimeError(f"CreateNewUsdzPackage failed for {self.name}")

        # Verify packaged USDZ opens cleanly
        verify_stage = Usd.Stage.Open(str(dst_usdz))
        if verify_stage is None:
            raise RuntimeError(f"Could not reopen generated USDZ: {dst_usdz}")
        return {"name": self.name, "triangles": total_tris, "usdzBytes": dst_usdz.stat().st_size}


# ---------- Asset Recipes ----------

def build_all_assets() -> List[Dict]:
    tex_root = ASSETS_SRC / "_textures"
    tex_root.mkdir(parents=True, exist_ok=True)
    stone_tex = tex_root / "stone.png"
    steel_tex = tex_root / "steel.png"
    walnut_tex = tex_root / "walnut.png"
    chevron_tex = tex_root / "chevron.png"
    deck_tex = tex_root / "deck.png"

    gen_stone_texture(stone_tex)
    gen_steel_riveted_texture(steel_tex)
    gen_walnut_texture(walnut_tex)
    gen_chevron_elastomer_texture(chevron_tex)
    gen_optical_deck_texture(deck_tex)

    ANDROID_MODELS_DIR.mkdir(parents=True, exist_ok=True)
    # Clean any stale v1 models before writing v2
    for stale in ANDROID_MODELS_DIR.glob("*.usdz"):
        stale.unlink()

    manifest: List[Dict] = []

    # 1. Aerospace Optical Testbed Table (2.40m W x 0.76m H x 1.32m D)
    b = PbrUsdAssetBuilder("LabTable")
    b.add_material("Deck", (0.14, 0.17, 0.22), roughness=0.38, metallic=0.25, texture_src=deck_tex)
    b.add_material("Titanium", (0.48, 0.52, 0.58), roughness=0.26, metallic=0.88, texture_src=steel_tex)
    b.add_material("DarkAnodized", (0.12, 0.14, 0.18), roughness=0.42, metallic=0.72)
    b.add_material("CyanGlow", (0.12, 0.85, 0.96), roughness=0.20, metallic=0.10, emissive=(0.10, 0.78, 0.92))
    b.add_beveled_box("DeckSlab", 0.0, 0.725, 0.0, 2.40, 0.07, 1.32, "Deck", bevel=0.014, uv_scale=0.45)
    # Perimeter titanium bumper rails & glowing side accent strips
    b.add_beveled_box("RailFront", 0.0, 0.725, 0.67, 2.44, 0.076, 0.028, "Titanium", bevel=0.008)
    b.add_beveled_box("RailBack", 0.0, 0.725, -0.67, 2.44, 0.076, 0.028, "Titanium", bevel=0.008)
    b.add_beveled_box("GlowFront", 0.0, 0.725, 0.686, 2.28, 0.014, 0.006, "CyanGlow", bevel=0.002)
    for sx_i, lx in enumerate((-1.02, 1.02)):
        for sz_i, lz in enumerate((-0.52, 0.52)):
            b.add_cylinder(f"LegCol_{sx_i}_{sz_i}", lx, 0.05, lz, 0.048, 0.044, 0.64, "Titanium", 20)
            b.add_cylinder(f"LegFoot_{sx_i}_{sz_i}", lx, 0.0, lz, 0.082, 0.068, 0.05, "DarkAnodized", 20)
            b.add_beveled_box(f"Clamp_{sx_i}_{sz_i}", lx * 1.15, 0.73, lz * 1.24, 0.09, 0.088, 0.09, "DarkAnodized", bevel=0.01)
    b.add_beveled_box("LowerCrossBeam", 0.0, 0.22, 0.0, 2.02, 0.055, 0.08, "DarkAnodized", bevel=0.01)
    manifest.append(b.export_usdz(ASSETS_SRC / "lab_table", ANDROID_MODELS_DIR / "lab_table.usdz"))

    # 2. Articulated Brass & Gunmetal Electromagnetic Rail-Cannon (pivots around origin (0,0,0)!)
    b = PbrUsdAssetBuilder("RailCannon")
    b.add_material("Gunmetal", (0.26, 0.29, 0.34), roughness=0.30, metallic=0.88, texture_src=steel_tex)
    b.add_material("Brass", (0.84, 0.64, 0.26), roughness=0.22, metallic=0.92)
    b.add_material("CyanCoil", (0.14, 0.88, 1.0), roughness=0.18, metallic=0.20, emissive=(0.14, 0.84, 0.98))
    b.add_material("Copper", (0.80, 0.44, 0.22), roughness=0.24, metallic=0.90)
    # Pivot centered at breech trunnion (0, 0, 0); barrel extends along +X to x = +0.52m
    b.add_beveled_box("BreechHousing", -0.06, 0.0, 0.0, 0.24, 0.16, 0.18, "Gunmetal", bevel=0.016)
    b.add_beveled_box("CapacitorTop", -0.08, 0.10, 0.0, 0.16, 0.06, 0.13, "Copper", bevel=0.010)
    # Dual upper & lower parallel accelerator rails
    b.add_beveled_box("RailUpper", 0.24, 0.052, 0.0, 0.52, 0.036, 0.095, "Brass", bevel=0.006)
    b.add_beveled_box("RailLower", 0.24, -0.052, 0.0, 0.52, 0.036, 0.095, "Brass", bevel=0.006)
    b.add_beveled_box("CoreChannel", 0.22, 0.0, 0.0, 0.46, 0.062, 0.064, "Gunmetal", bevel=0.005)
    # 4 glowing cyan inductive accelerator coils spaced along barrel
    for idx, cx_coil in enumerate((0.10, 0.21, 0.32, 0.43)):
        b.add_cylinder(f"Coil_{idx}", cx_coil, 0.0, 0.0, 0.072, 0.072, 0.024, "CyanCoil", 20, axis="x")
    # Heavy trunnion end caps
    b.add_cylinder("TrunnionPivot", 0.0, 0.0, -0.115, 0.048, 0.048, 0.23, "Brass", 18, axis="z")
    manifest.append(b.export_usdz(ASSETS_SRC / "rail_cannon", ANDROID_MODELS_DIR / "rail_cannon.usdz"))

    # 2b. Cannon Pedestal Mount (static on optical bench, supports trunnion at y = +0.24m)
    b = PbrUsdAssetBuilder("CannonPedestal")
    b.add_material("Gunmetal", (0.24, 0.27, 0.32), roughness=0.32, metallic=0.86, texture_src=steel_tex)
    b.add_material("Brass", (0.82, 0.62, 0.25), roughness=0.24, metallic=0.90)
    b.add_cylinder("BasePlate", 0.0, 0.0, 0.0, 0.16, 0.14, 0.045, "Gunmetal", 24)
    b.add_beveled_box("YokeL", 0.0, 0.14, -0.105, 0.10, 0.22, 0.034, "Gunmetal", bevel=0.006)
    b.add_beveled_box("YokeR", 0.0, 0.14, 0.105, 0.10, 0.22, 0.034, "Gunmetal", bevel=0.006)
    b.add_cylinder("YokeRing", 0.0, 0.045, 0.0, 0.11, 0.10, 0.025, "Brass", 20)
    manifest.append(b.export_usdz(ASSETS_SRC / "cannon_pedestal", ANDROID_MODELS_DIR / "cannon_pedestal.usdz"))

    # 3. Glowing Trajectory Preview Node (0.028m radius sphere)
    b = PbrUsdAssetBuilder("TrajectoryDot")
    b.add_material("HoloCyan", (0.16, 0.92, 1.0), roughness=0.12, metallic=0.05, emissive=(0.18, 0.92, 1.0))
    b.add_sphere("Orb", 0.0, 0.0, 0.0, 0.024, "HoloCyan", rings=10, sectors=16)
    manifest.append(b.export_usdz(ASSETS_SRC / "trajectory_dot", ANDROID_MODELS_DIR / "trajectory_dot.usdz"))

    # 4. Forged Chrome 8 kg Impact Cannonball (diameter 0.20m, centered at y=0.10m)
    b = PbrUsdAssetBuilder("SteelCannonball")
    b.add_material("Chrome", (0.82, 0.85, 0.90), roughness=0.14, metallic=0.96, texture_src=steel_tex)
    b.add_material("PlasmaBand", (0.98, 0.42, 0.14), roughness=0.22, metallic=0.20, emissive=(0.88, 0.32, 0.08))
    b.add_sphere("MainSphere", 0.0, 0.10, 0.0, 0.10, "Chrome", rings=16, sectors=28)
    b.add_cylinder("EquatorBand", 0.0, 0.088, 0.0, 0.103, 0.103, 0.024, "PlasmaBand", 28)
    manifest.append(b.export_usdz(ASSETS_SRC / "steel_sphere", ANDROID_MODELS_DIR / "steel_sphere.usdz"))

    # 5. Architectural Fluted Ashlar Stone Pier (exact 0.20 x 0.32 x 0.24 m)
    b = PbrUsdAssetBuilder("StonePier")
    b.add_material("AshlarStone", (0.55, 0.58, 0.62), roughness=0.58, metallic=0.06, texture_src=stone_tex)
    b.add_material("WarmBrass", (0.82, 0.64, 0.28), roughness=0.24, metallic=0.90)
    b.add_beveled_box("Plinth", 0.0, 0.025, 0.0, 0.20, 0.05, 0.24, "AshlarStone", bevel=0.008, uv_scale=3.0)
    b.add_beveled_box("BrassBaseTrim", 0.0, 0.056, 0.0, 0.184, 0.012, 0.224, "WarmBrass", bevel=0.003)
    b.add_beveled_box("ShaftCore", 0.0, 0.16, 0.0, 0.164, 0.20, 0.204, "AshlarStone", bevel=0.008, uv_scale=3.2)
    # 4 corner fluted ribs for real architectural depth
    for sx_i, rx in enumerate((-0.074, 0.074)):
        for sz_i, rz in enumerate((-0.094, 0.094)):
            b.add_beveled_box(f"Rib_{sx_i}_{sz_i}", rx, 0.16, rz, 0.032, 0.196, 0.032, "AshlarStone", bevel=0.004, uv_scale=3.0)
    b.add_beveled_box("BrassCapTrim", 0.0, 0.264, 0.0, 0.184, 0.012, 0.224, "WarmBrass", bevel=0.003)
    b.add_beveled_box("Capital", 0.0, 0.295, 0.0, 0.20, 0.05, 0.24, "AshlarStone", bevel=0.008, uv_scale=3.0)
    manifest.append(b.export_usdz(ASSETS_SRC / "stone_pier", ANDROID_MODELS_DIR / "stone_pier.usdz"))

    # 6. Riveted Steel I-Beam Bridge Girder (exact 0.66 x 0.09 x 0.22 m)
    b = PbrUsdAssetBuilder("SteelGirder")
    b.add_material("RivetedSteel", (0.48, 0.53, 0.60), roughness=0.28, metallic=0.88, texture_src=steel_tex)
    b.add_material("BrassPlate", (0.84, 0.65, 0.28), roughness=0.22, metallic=0.92)
    # Bottom flange, central I-web, top flange
    b.add_beveled_box("BottomFlange", 0.0, 0.012, 0.0, 0.66, 0.024, 0.22, "RivetedSteel", bevel=0.004, uv_scale=2.5)
    b.add_beveled_box("CenterWeb", 0.0, 0.045, 0.0, 0.64, 0.044, 0.08, "RivetedSteel", bevel=0.003, uv_scale=2.5)
    b.add_beveled_box("TopFlange", 0.0, 0.078, 0.0, 0.66, 0.024, 0.22, "RivetedSteel", bevel=0.004, uv_scale=2.5)
    # 5 vertical structural gusset stiffeners + brass end caps
    for idx, gx in enumerate((-0.28, -0.14, 0.0, 0.14, 0.28)):
        b.add_beveled_box(f"Stiffener_{idx}", gx, 0.045, 0.0, 0.022, 0.052, 0.20, "BrassPlate" if idx in (0, 4) else "RivetedSteel", bevel=0.003)
    manifest.append(b.export_usdz(ASSETS_SRC / "steel_girder", ANDROID_MODELS_DIR / "steel_girder.usdz"))

    # 7. Heavy Walnut & Iron Ballast Block (exact 0.26 x 0.16 x 0.24 m)
    b = PbrUsdAssetBuilder("WalnutBallast")
    b.add_material("Walnut", (0.58, 0.38, 0.22), roughness=0.44, metallic=0.0, texture_src=walnut_tex)
    b.add_material("ForgedIron", (0.20, 0.22, 0.26), roughness=0.32, metallic=0.84, texture_src=steel_tex)
    b.add_beveled_box("TimberCore", 0.0, 0.08, 0.0, 0.26, 0.16, 0.24, "Walnut", bevel=0.012, uv_scale=3.0)
    b.add_beveled_box("IronStrapL", -0.085, 0.08, 0.0, 0.024, 0.162, 0.244, "ForgedIron", bevel=0.004)
    b.add_beveled_box("IronStrapR", 0.085, 0.08, 0.0, 0.024, 0.162, 0.244, "ForgedIron", bevel=0.004)
    manifest.append(b.export_usdz(ASSETS_SRC / "walnut_block", ANDROID_MODELS_DIR / "walnut_block.usdz"))

    # 8. Industrial Chevron Elastomer Shock Absorber Bumper (exact 0.18 x 0.26 x 0.24 m)
    b = PbrUsdAssetBuilder("ShockBumper")
    b.add_material("ChevronRubber", (0.94, 0.42, 0.16), roughness=0.38, metallic=0.0, texture_src=chevron_tex)
    b.add_material("SteelFrame", (0.24, 0.27, 0.32), roughness=0.30, metallic=0.86, texture_src=steel_tex)
    b.add_beveled_box("BaseFoot", 0.0, 0.02, 0.0, 0.18, 0.04, 0.24, "SteelFrame", bevel=0.006)
    b.add_beveled_box("ElastomerCore", 0.0, 0.13, 0.0, 0.165, 0.18, 0.22, "ChevronRubber", bevel=0.014, uv_scale=3.5)
    b.add_beveled_box("TopPlate", 0.0, 0.24, 0.0, 0.18, 0.04, 0.24, "SteelFrame", bevel=0.006)
    manifest.append(b.export_usdz(ASSETS_SRC / "shock_bumper", ANDROID_MODELS_DIR / "shock_bumper.usdz"))

    # 9. Hero Objective Payload: Sapphire Energy Reactor Core in Copper Cage (exact 0.20 x 0.22 x 0.20 m)
    b = PbrUsdAssetBuilder("ReactorCore")
    b.add_material("BrushedCopper", (0.82, 0.46, 0.24), roughness=0.22, metallic=0.92)
    b.add_material("DarkTitanium", (0.18, 0.20, 0.25), roughness=0.30, metallic=0.85)
    b.add_material("SapphirePlasma", (0.14, 0.72, 1.0), roughness=0.10, metallic=0.10, emissive=(0.12, 0.68, 1.0))
    b.add_beveled_box("BasePedestal", 0.0, 0.02, 0.0, 0.20, 0.04, 0.20, "DarkTitanium", bevel=0.007)
    b.add_beveled_box("TopCap", 0.0, 0.20, 0.0, 0.20, 0.04, 0.20, "DarkTitanium", bevel=0.007)
    # 4 corner copper containment struts
    for sx_i, cx_s in enumerate((-0.078, 0.078)):
        for sz_i, cz_s in enumerate((-0.078, 0.078)):
            b.add_cylinder(f"Strut_{sx_i}_{sz_i}", cx_s, 0.04, cz_s, 0.014, 0.014, 0.14, "BrushedCopper", 14)
    # Central glowing sapphire fusion core orb
    b.add_sphere("PlasmaCore", 0.0, 0.11, 0.0, 0.068, "SapphirePlasma", rings=14, sectors=22)
    b.add_cylinder("CoreRing", 0.0, 0.10, 0.0, 0.076, 0.076, 0.02, "BrushedCopper", 22)
    manifest.append(b.export_usdz(ASSETS_SRC / "reactor_core", ANDROID_MODELS_DIR / "reactor_core.usdz"))

    # 10. Beveled Cobalt-Obsidian Ceramic Domino Monolith (exact 0.06 x 0.34 x 0.20 m)
    b = PbrUsdAssetBuilder("DominoMonolith")
    b.add_material("CobaltCeramic", (0.10, 0.26, 0.56), roughness=0.20, metallic=0.15)
    b.add_material("GoldTrim", (0.86, 0.68, 0.26), roughness=0.20, metallic=0.92)
    b.add_material("IvoryPip", (0.95, 0.94, 0.88), roughness=0.25, metallic=0.0)
    b.add_beveled_box("Slab", 0.0, 0.17, 0.0, 0.06, 0.34, 0.20, "CobaltCeramic", bevel=0.009)
    b.add_beveled_box("Divider", 0.0, 0.17, 0.0, 0.064, 0.014, 0.18, "GoldTrim", bevel=0.002)
    b.add_cylinder("TopPip", -0.032, 0.255, 0.0, 0.022, 0.022, 0.064, "IvoryPip", 16, axis="x")
    b.add_cylinder("BotPipL", -0.032, 0.085, -0.042, 0.019, 0.019, 0.064, "IvoryPip", 16, axis="x")
    b.add_cylinder("BotPipR", -0.032, 0.085, 0.042, 0.019, 0.019, 0.064, "IvoryPip", 16, axis="x")
    manifest.append(b.export_usdz(ASSETS_SRC / "domino_monolith", ANDROID_MODELS_DIR / "domino_monolith.usdz"))

    (ASSETS_SRC / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    for item in manifest:
        print(f"  [OK] {item['name']}.usdz — {item['triangles']} tris, {item['usdzBytes']:,} bytes")
    print(f"Exported {len(manifest)} studio-grade textured PBR OpenUSD .usdz assets into {ANDROID_MODELS_DIR}")
    return manifest


if __name__ == "__main__":
    build_all_assets()
