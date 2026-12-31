"""Build the base mod first, then the Create Fly add-on, and run the checks."""
import argparse
from hashlib import sha256
import os
import shutil
import subprocess
import sys

from tools.assets import prepare, ROOT, CACHE


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true", help="Use previously cached dependencies and assets")
    parser.add_argument("--gradle", default="gradle", help="Gradle executable name or path")
    args = parser.parse_args()
    gradle = shutil.which(args.gradle)
    if not gradle:
        parser.error("Install Gradle 9.9.3 or supply --gradle PATH.")
    create = ROOT / "addon/libs/create-fly-26.3-6.0.9-3.jar"
    if not create.is_file() or sha256(create.read_bytes()).hexdigest() != \
            "b8888a817550950b1dc8815ffb94f5e6c35ea129f08a8ae3aecc55ff1053ed65":
        parser.error(f"Place the Create Fly 6.0.9-3 (26.3) dependency at {create}. See README.md.")
    prepare(args.offline)
    temp = CACHE / "tmp"
    temp.mkdir(exist_ok=True)
    env = os.environ.copy()
    env.setdefault("GRADLE_USER_HOME", str(CACHE / "gradle"))
    env.update(TEMP=str(temp), TMP=str(temp), TMPDIR=str(temp))
    command = [gradle, f"-Djava.io.tmpdir={temp}", "build"]
    if args.offline:
        command.append("--offline")
    for module in ("core", "addon"):
        subprocess.run(command, cwd=ROOT / module, check=True, env=env)
        if module == "core":
            subprocess.run([sys.executable, "check_assets.py"], cwd=ROOT / module, check=True, env=env)
    print("Build complete: core/build/libs/ and addon/build/libs/")


if __name__ == "__main__":
    main()
