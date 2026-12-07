"""Escape bare apostrophes inside Android <string>/<item> text (aapt rejects them). Idempotent.

    python -I tools/fix_apostrophes.py app/src/main/res/values/strings.xml
"""
import re
import sys

path = sys.argv[1]
src = open(path, encoding="utf-8").read()
fixed = re.sub(r"(<(?:string|item)\b[^>]*>)(.*?)(</(?:string|item)>)",
               lambda m: m.group(1) + re.sub(r"(?<!\\)'", r"\\'", m.group(2)) + m.group(3), src, flags=re.S)
open(path, "w", encoding="utf-8").write(fixed)
print("escaped", fixed.count("\\'") - src.count("\\'"), "apostrophes")
