"""Package Gradle's single release APK with metadata consumed by Android TVs."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess


# Public certificate shared by official releases 1001 through 1003.
OFFICIAL_CERT = "07fa8b4c62cd439cb403c870a0185c612235e51bc8f730fee93eaebfb17496e8"


def verified_signer(apk: Path) -> str:
    sdk = Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
    jar = sdk / "build-tools/35.0.0/lib/apksigner.jar"
    verifier = Path(__file__).with_name("VerifyUpdateSigner.java")
    digest = subprocess.check_output(
        ["java", "-cp", str(jar), str(verifier), str(apk)], text=True,
    ).strip()
    if not re.fullmatch(r"[0-9a-f]{64}", digest):
        raise ValueError("Expected one verified APK certificate fingerprint")
    return digest


def prepare_release(apk_directory: Path, output_directory: Path) -> dict:
    metadata = json.loads((apk_directory / "output-metadata.json").read_text(encoding="utf-8"))
    if metadata["applicationId"] != "com.tellyo.app" or metadata["variantName"] != "release":
        raise ValueError("Expected the Tellyo release variant")
    elements = metadata["elements"]
    if len(elements) != 1 or elements[0]["filters"]:
        raise ValueError("Updates require one universal APK")
    element = elements[0]
    apk = apk_directory / element["outputFile"]
    if not apk.is_file() or "unsigned" in apk.name:
        raise ValueError("A signed release APK is required")
    size = apk.stat().st_size
    if not 0 < size <= 200 * 1024 * 1024:
        raise ValueError("APK size is outside the updater's limit")
    signer = verified_signer(apk)
    repository = os.environ.get("GITHUB_REPOSITORY", "lHyperionl/Tellyo")
    if repository.lower() == "lhyperionl/tellyo" and signer != OFFICIAL_CERT:
        raise ValueError("APK signing certificate differs from previous official Tellyo releases")
    with apk.open("rb") as source:
        checksum = hashlib.file_digest(source, "sha256").hexdigest()
    manifest = {
        "schemaVersion": 1,
        "applicationId": metadata["applicationId"],
        "versionCode": element["versionCode"],
        "versionName": element["versionName"],
        "minSdk": metadata["minSdkVersionForDexing"],
        "apkAsset": "tellyo.apk",
        "signerSha256": signer,
        "sha256": checksum,
        "sizeBytes": size,
    }
    output_directory.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(apk, output_directory / "tellyo.apk")
    (output_directory / "tellyo-update.json").write_text(
        json.dumps(manifest, indent=2) + "\n", encoding="utf-8"
    )
    return manifest


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk_directory", type=Path)
    parser.add_argument("output_directory", type=Path)
    args = parser.parse_args()
    prepare_release(args.apk_directory, args.output_directory)
