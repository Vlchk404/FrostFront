"""Build the FrostFront resource pack zip.

The base tree (resourcepack/) is the public part that is committed to GitHub.
The Supplementaries sack textures/models live in local_sack/ and are overlaid
on top only for the server-served zip (private, whitelisted players, per the
Supplementaries Team License - not redistributed publicly).
"""
import os
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.join(HERE, "resourcepack")
LOCAL = os.path.join(HERE, "local_sack")
OUT = os.path.join(HERE, "FrostFront-Pack-0.1.0.zip")


def collect(root):
    files = {}
    for dirpath, _, names in os.walk(root):
        for n in names:
            full = os.path.join(dirpath, n)
            arc = os.path.relpath(full, root).replace("\\", "/")
            files[arc] = full
    return files


def main():
    files = collect(BASE)
    if os.path.isdir(LOCAL):
        files.update(collect(LOCAL))  # private overlay wins
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
        for arc in sorted(files):
            z.write(files[arc], arc)
    print("built", OUT, len(files), "files")


if __name__ == "__main__":
    main()
