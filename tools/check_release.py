"""Looks inside the finished APK and AAB for the mistakes that Google Play rejects.

    python3 tools/check_release.py app-debug.apk app-release.aab

Checks that the engine is there for 64-bit ARM, that it loads on phones with 16 KB memory pages, that no
model file or key was packed by accident, and that the rules, grammar and licences were.
"""
import struct
import sys
import zipfile

NEEDED = ["prefilter_rules.json", "safety_net.json", "safety.gbnf", "licences/apache-2.0.txt", "licences/llama.cpp.txt",
          "licences/word-lists.txt", "licences/clerk.txt", "licences/protobuf.txt", "words/words.txt", "words/next.txt", "words/fixes.txt"]
FORBIDDEN = (".gguf", ".jks", ".keystore", "local.properties", "keystore.properties")
PAGE = 16 * 1024


def load_alignments(elf: bytes) -> list[int]:
    """The p_align of each PT_LOAD segment in a 64-bit little-endian ELF file."""
    assert elf[:6] == b"\x7fELF\x02\x01", "not a 64-bit ELF file"
    start, = struct.unpack_from("<Q", elf, 32)
    size, count = struct.unpack_from("<HH", elf, 54)
    headers = [struct.unpack_from("<IIQQQQQQ", elf, start + i * size) for i in range(count)]
    return [h[7] for h in headers if h[0] == 1]


def check(path: str) -> list[str]:
    problems = []
    with zipfile.ZipFile(path) as z:
        names = z.namelist()
        engines = [n for n in names if n.endswith("lib/arm64-v8a/libsafety_llama.so")]
        if not engines:
            problems.append("the engine is missing")
        for name in names:
            if name.endswith(FORBIDDEN):
                problems.append(f"{name} must not be packed")
            if name.endswith(".so") and ("/arm64-v8a/" in name or "/x86_64/" in name) and "BUNDLE-METADATA" not in name:
                if any(a % PAGE for a in load_alignments(z.read(name))):
                    problems.append(f"{name} is not aligned for 16 KB pages")
        for asset in NEEDED:
            if not any(n.endswith("assets/" + asset) for n in names):
                problems.append(f"assets/{asset} is missing")
        if path.endswith(".aab") and not any(n.endswith("baseline.prof") for n in names):
            problems.append("the start-up profile is missing")
        signed = any(n.startswith("META-INF/") and n.endswith((".RSA", ".EC", ".DSA")) for n in names)
        size = sum(i.compress_size for i in z.infolist()) / 1e6
        print(f"{path}: {size:.1f} MB, {len(engines)} engine" + (", signed" if signed else ""))
    return problems


failed = False
for file in sys.argv[1:]:
    for problem in check(file):
        failed = True
        print(f"  problem: {problem}")
sys.exit(failed)
