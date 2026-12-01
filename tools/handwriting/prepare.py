"""Prepare public handwriting image crops and local stroke input for the BetterNotes evaluation."""

import argparse
import csv
import hashlib
import io
import json
import pickle
import random
import re
import string
import urllib.request
import zipfile
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import urlencode, urlsplit

import numpy as np
from PIL import Image, ImageOps


SERVER = "https://datasets-server.huggingface.co"
FIELDS = ("id", "corpus", "image", "text")
BRUSH_SHA256 = "a4e35bcfc65e3e1218b7c6d7d204f2e7479d1fb73cd4974d7c67a9a491ccff81"


def get(url):
    if urlsplit(url).netloc != urlsplit(SERVER).netloc or urlsplit(url).scheme != "https":
        raise ValueError("Unexpected dataset asset origin")
    with urllib.request.urlopen(url, timeout=30) as response:
        return response.read()


def rows(root, language, dataset, split, limit):
    cache = root / f"{language}-rows.json"
    if not cache.exists():
        query = urlencode({"dataset": dataset, "config": "default", "split": split, "offset": 0, "length": limit})
        cache.write_bytes(get(f"{SERVER}/rows?{query}"))
    return json.loads(cache.read_bytes())["rows"]


def german_crops(root):
    records = rows(root, "de", "fhswf/german_handwriting", "train", 80)
    for record in records:
        data = record["row"]
        text = data["text"].strip()
        if 19 <= len(text) <= 68 and len(text.split()) >= 3:
            yield (f"de-{record['row_idx']:03}", "de-lines", text, None), data["image"]["src"]


def english_crops(root):
    records = rows(root, "en", "radhakrishnadeshpande/gnhk-pagelevel", "test", 25)
    for record in records:
        data = record["row"]
        lines = defaultdict(list)
        for word in json.loads(data["annotations"]):
            lines[word["line_idx"]].append(word)
        count = 0
        for line, words in sorted(lines.items()):
            if len(words) < 3 or any(word["type"] != "H" or "%" in word["text"] for word in words):
                continue
            words.sort(key=lambda word: min(word["polygon"][f"x{i}"] for i in range(4)))
            text = " ".join(word["text"] for word in words)
            if not 19 <= len(text) <= 68:
                continue
            xs = [word["polygon"][f"x{i}"] for word in words for i in range(4)]
            ys = [word["polygon"][f"y{i}"] for word in words for i in range(4)]
            bounds = (min(xs), min(ys), max(xs), max(ys))
            yield (f"{Path(data['filename']).stem}-{line}", "en-lines", text, bounds), data["image"]["src"]
            count += 1
            if count == 2:
                break


def save_crops(root, output, records):
    def save_page(item):
        url, crops = item
        paths = [root / "images" / f"{crop[0]}.png" for crop in crops]
        if not all(path.exists() for path in paths):
            with Image.open(io.BytesIO(get(url))) as page:
                for (_, _, _, bounds), path in zip(crops, paths):
                    # Preserve the dataset coordinate system and add a border after cropping.
                    if bounds is not None:
                        left, top, right, bottom = bounds
                        bounds = (max(0, left), max(0, top), min(page.width, right), min(page.height, bottom))
                    image = page if bounds is None else page.crop(bounds)
                    ImageOps.expand(image.convert("RGB"), border=max(1, image.height // 32), fill="white").save(path)
        return [(name, corpus, path.relative_to(root).as_posix(), text) for (name, corpus, text, _), path in zip(crops, paths)]

    (root / "images").mkdir(exist_ok=True)
    by_page = defaultdict(list)
    for crop, url in records:
        by_page[url].append(crop)
    with ThreadPoolExecutor(max_workers=8) as pool, output.open("w", encoding="utf-8", newline="") as manifest:
        writer = csv.writer(manifest, delimiter="\t")
        writer.writerow(FIELDS)
        for page in pool.map(save_page, by_page.items()):
            writer.writerows(page)


class TrajectoryReader(pickle.Unpickler):
    """The publisher serializes NumPy arrays. Only allow the constructors needed for those arrays."""

    def find_class(self, module, name):
        if module == "numpy" and name in ("ndarray", "dtype"):
            return getattr(np, name)
        if module in ("numpy.core.multiarray", "numpy._core.multiarray") and name == "_reconstruct":
            return np._core.multiarray._reconstruct
        raise pickle.UnpicklingError(f"Unsupported trajectory value: {module}.{name}")


def trajectory_words(archive_path):
    def read(archive, entry):
        suffixes = (f"/0/{entry}_f.pkl", f"/0/{entry}_l.pkl")
        name, = (name for name in archive.namelist() if name.endswith(suffixes))
        with archive.open(name) as stream:
            return TrajectoryReader(stream, encoding="latin1").load()

    # Dataset labels 0–51 are ASCII letters, followed by umlauts and ß. 59 ends the label.
    alphabet = string.ascii_uppercase + string.ascii_lowercase + "ÄÖÜäöüß"
    with zipfile.ZipFile(archive_path) as archive:
        labels = read(archive, "all_val_gt")
        paths = read(archive, "all_val_gt_traj")
    taken = set()
    for label, points in zip(labels, paths, strict=True):
        text = "".join(alphabet[index] for index in label if index != len(alphabet))
        if text in taken or not 4 <= len(text) <= 12 or not np.isfinite(points).all():
            continue
        height = np.ptp(points[:, 1])
        if height <= 0 or np.ptp(points[:, 0]) / height < 1:
            continue
        yield text, (points - points.min(axis=0)) * (30.0 / height)
        taken.add(text)
        if len(taken) == 36:
            break


def save_stroke_lines(root, archives, brush_archive):
    directory = root / "trajectories"
    directory.mkdir(exist_ok=True)
    with (directory / "lines.tsv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t")
        writer.writerow(("id", "corpus", "text"))
        for number, archive in enumerate(archives, 1):
            words = list(trajectory_words(archive))
            for index in range(0, len(words) - 2, 3):
                line_id = f"onhw-{number}-{index // 3:02}"
                line = words[index:index + 3]
                writer.writerow((line_id, "de-stroke-lines", " ".join(text for text, _ in line)))
                write_strokes(directory, line_id, join_words(line))

        for line_id, text, paths in synthetic_stroke_lines(root):
            writer.writerow((line_id, "en-synthetic-strokes", text))
            write_strokes(directory, line_id, paths)

        if brush_archive:
            for line_id, text, paths in brush_stroke_lines(brush_archive):
                writer.writerow((line_id, "en-stroke-lines", text))
                write_strokes(directory, line_id, paths)


def brush_stroke_lines(archive_path):
    with archive_path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != BRUSH_SHA256:
            raise ValueError(f"Checksum mismatch: {archive_path}")
    entries = defaultdict(list)
    with zipfile.ZipFile(archive_path) as archive:
        for name in archive.namelist():
            if match := re.fullmatch(r"BRUSH/(\d+)/(\d+)", name):
                writer, drawing = map(int, match.groups())
                entries[writer].append((drawing, name))
        sample_order = random.Random(20261201)
        for writer in sorted(entries)[::7][:24]:
            drawings = sorted(entries[writer])
            sample_order.shuffle(drawings)
            for drawing, name in drawings:
                with archive.open(name) as stream:
                    sentence, points, _ = TrajectoryReader(stream).load()
                sentence = " ".join(sentence.split())
                words = re.findall(r"[A-Za-z]{4,}", sentence)
                if not 19 <= len(sentence) <= 68 or len(words) < 3:
                    continue
                paths = split_brush_strokes(points)
                if paths:
                    yield f"brush-{writer}-{drawing}", sentence, paths
                    break


def split_brush_strokes(points):
    if points.ndim != 2 or points.shape[1] != 3 or len(points) < 2 or not np.isfinite(points).all():
        return []
    xy = points[:, :2]
    height = np.ptp(xy[:, 1])
    if height <= 0 or np.ptp(xy[:, 0]) / height < 1:
        return []
    # A set flag ends the stroke at this point, so it remains in the preceding segment.
    boundaries = np.flatnonzero(points[:-1, 2] == 1) + 1
    return np.split((xy - xy.min(axis=0)) * (30.0 / height), boundaries)


def synthetic_stroke_lines(root):
    used_styles = set()
    for record in rows(root, "penpal", "breitburg/penpal", "train", 75):
        data = record["row"]
        text = data["text"].strip()
        style = data["author"]
        if style in used_styles or not 19 <= len(text) <= 68 or len(text.split()) < 3:
            continue
        paths = [
            np.asarray([(point["x"], point["y"]) for point in stroke["points"]])
            for word in data["strokes"] for stroke in word if stroke["points"]
        ]
        if not paths:
            continue
        points = np.concatenate(paths)
        height = np.ptp(points[:, 1])
        if height <= 0 or not np.isfinite(points).all():
            continue
        origin = points.min(axis=0)
        yield f"penpal-{record['row_idx']:03}", text, [(path - origin) * (30.0 / height) for path in paths]
        used_styles.add(style)


def join_words(words):
    offset = 0
    for _, points in words:
        # The export only has x/y. Treat discontinuities as estimated pen lifts.
        distances = np.linalg.norm(np.diff(points, axis=0), axis=1)
        boundaries = np.flatnonzero(distances > 10) + 1
        yield from np.split(points + (offset, 0), boundaries)
        offset += float(points[:, 0].max()) + 15


def write_strokes(directory, line_id, paths):
    with (directory / f"{line_id}.strokes").open("w", encoding="utf-8") as strokes:
        for path in paths:
            strokes.write(" ".join(f"{x:.3f},{y:.3f}" for x, y in path) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--images", action="store_true", help="download the public line and page images")
    parser.add_argument("--trajectories", nargs="+", type=Path, help="local OnHW wordsTraj archives")
    parser.add_argument("--brush", type=Path, help="local original BRUSH dataset archive")
    args = parser.parse_args()
    args.root.mkdir(parents=True, exist_ok=True)
    if args.images:
        crops = list(german_crops(args.root)) + list(english_crops(args.root))
        save_crops(args.root, args.root / "images.tsv", crops)
    if args.trajectories or args.brush:
        save_stroke_lines(args.root, args.trajectories or [], args.brush)


if __name__ == "__main__":
    main()
