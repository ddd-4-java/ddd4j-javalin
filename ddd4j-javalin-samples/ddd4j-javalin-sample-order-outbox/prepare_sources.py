"""只为旧 Outbox 示例读取 DDD4J 2.0.x 移除前的共享源码，禁止混用新版同名 SNAPSHOT。"""

import argparse
import hashlib
import io
from pathlib import Path, PurePosixPath
import shutil
import subprocess
import tarfile
from urllib.request import urlopen

from order_javadocs import documented

REVISION = "c07cd4a396274cd391cce741aa9b371c1583c3f0"
DIGEST = "97a2f55a3357b3ffdf665720d13bd9fc36ff6a3cff3597903034b59f95bd3e58"
ROOTS = tuple(f"ddd4j-samples/ddd4j-sample-order-{module}/src/main/"
              for module in ("application", "domain", "jdbc", "local"))
UPSTREAM = Path(__file__).resolve().parents[3] / "ddd4j"


def read_sources(stream):
    files = {}
    with tarfile.open(fileobj=stream, mode="r|*") as archive:
        for item in archive:
            name = item.name.removeprefix(f"ddd4j-{REVISION}/")
            if item.isfile() and name.startswith(ROOTS):
                if ".." in PurePosixPath(name).parts or name in files:
                    raise ValueError("Invalid upstream path")
                files[name] = archive.extractfile(item).read()
    digest = hashlib.sha256()
    for name, data in sorted(files.items()):
        digest.update(name.encode() + b"\0" + hashlib.sha256(data).digest())
    if digest.hexdigest() != DIGEST:
        raise ValueError("Unexpected DDD4J order sources, refusing to compile")
    return files


def sources(offline):
    if (UPSTREAM / ".git").exists() and shutil.which("git"):
        snapshot = subprocess.run(["git", "-C", str(UPSTREAM), "archive", REVISION, *ROOTS],
                                  stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        if snapshot.returncode == 0:
            return read_sources(io.BytesIO(snapshot.stdout))
    if offline:
        raise RuntimeError(f"Offline build requires ../ddd4j with commit {REVISION}")
    url = f"https://codeload.github.com/ddd-4-java/ddd4j/tar.gz/{REVISION}"
    with urlopen(url, timeout=60) as response:
        return read_sources(response)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--offline", required=True, choices=("true", "false"))
    args = parser.parse_args()
    destination = Path(__file__).resolve().parent / "target" / "order-sources"
    for name, content in sources(args.offline == "true").items():
        path = destination / name.split("/src/main/", 1)[1]
        if path.suffix == ".java":
            content = documented(content, path.stem)
        if not path.is_file() or path.read_bytes() != content:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(content)


if __name__ == "__main__":
    main()
