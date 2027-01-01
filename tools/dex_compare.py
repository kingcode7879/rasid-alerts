#!/usr/bin/env python3
# أداة أُضيفت أثناء الاسترجاع (ليست من المشروع الأصلي).
# تقارن تفريغَي dexdump -d (أصلي مقابل مبني) دالةً دالة بعد تطبيع فروق
# المترجم التافهة: أرقام المسجلات وعناوين الفروع وفهارس الجداول.
# الاستخدام: dexdump -d orig/classes.dex > orig.txt
#            dexdump -d built/classes.dex > built.txt
#            python3 tools/dex_compare.py orig.txt built.txt
import re
import sys
from collections import Counter

METHOD_RE = re.compile(r"\|\[[0-9a-f]+\] (.+)$")
INSN_RE = re.compile(r"\|[0-9a-f]+: (\S+)(?:\s+(.*?))?\s*$")


def parse(path):
    methods = {}
    current = None
    in_catches = False
    for line in open(path, errors="ignore"):
        m = METHOD_RE.search(line)
        if m:
            current = m.group(1).strip()
            methods[current] = {"insns": [], "catches": []}
            in_catches = False
            continue
        if current is None:
            continue
        if "catches" in line and ":" in line:
            in_catches = "(none)" not in line
            continue
        if in_catches:
            cm = re.search(r"(L[\w/$]+;) ->", line)
            if cm:
                methods[current]["catches"].append(cm.group(1))
                continue
            if "positions" in line or "locals" in line:
                in_catches = False
        im = INSN_RE.search(line)
        if im and "|" in line and "insns size" not in line:
            opcode, operands = im.group(1), (im.group(2) or "")
            operands = operands.split("//")[0].strip()
            methods[current]["insns"].append((opcode, operands))
    return methods


def normalize(insns):
    out = []
    for opcode, operands in insns:
        op = re.sub(r"\bv\d+\b", "v", operands)          # register numbers
        op = re.sub(r"\bp\d+\b", "p", op)
        op = re.sub(r"\+[0-9a-f]+", "+L", op)           # branch offsets
        op = re.sub(r"-[0-9a-f]+", "-L", op)
        op = re.sub(r"@\d+", "@", op)                   # table indexes
        op = re.sub(r"access\$\d+", "access$", op)      # synthetic accessor numbering
        op = re.sub(r"val\$\w+", "val$", op)            # captured-variable names
        # interface vs concrete collection type in invoke target
        op = re.sub(r"Ljava/util/(?:ArrayList|LinkedList);\.(add|addAll|get|size|isEmpty|iterator|contains|remove|subList|clear):",
                    r"Ljava/util/List;.\1:", op)
        op = re.sub(r"Ljava/util/(?:HashSet|LinkedHashSet);\.(add|addAll|contains|remove|size|isEmpty|iterator|clear):",
                    r"Ljava/util/Set;.\1:", op)
        op = re.sub(r"Ljava/util/(?:HashMap|LinkedHashMap);\.(put|get|containsKey|containsValue|remove|size|isEmpty|keySet|values|entrySet|clear):",
                    r"Ljava/util/Map;.\1:", op)
        op = op.replace("Ljava/io/FileInputStream;.read:", "Ljava/io/InputStream;.read:")
        op = op.replace("Ljava/io/FileOutputStream;.write:", "Ljava/io/OutputStream;.write:")
        op = op.replace("Ljava/io/FileOutputStream;.flush:", "Ljava/io/OutputStream;.flush:")
        out.append(opcode + " " + op)
    return out


def fingerprint(insns):
    opcodes = Counter(op for op, _ in insns)
    refs = Counter()
    consts = Counter()
    for opcode, operands in insns:
        for ref in re.findall(r"(L[\w/$]+;(?:\.[\w$<>]+(?::\S+)?)?)", operands):
            ref = re.sub(r"access\$\d+", "access$", ref)
            ref = re.sub(r"val\$\w+", "val$", ref)
            ref = re.sub(r"Ljava/util/(?:ArrayList|LinkedList);\.(add|addAll|get|size|isEmpty|iterator|contains|remove|subList|clear):",
                         r"Ljava/util/List;.\1:", ref)
            ref = re.sub(r"Ljava/util/(?:HashSet|LinkedHashSet);\.(add|addAll|contains|remove|size|isEmpty|iterator|clear):",
                         r"Ljava/util/Set;.\1:", ref)
            ref = re.sub(r"Ljava/util/(?:HashMap|LinkedHashMap);\.(put|get|containsKey|containsValue|remove|size|isEmpty|keySet|values|entrySet|clear):",
                         r"Ljava/util/Map;.\1:", ref)
            ref = ref.replace("Ljava/io/FileInputStream;.read:", "Ljava/io/InputStream;.read:")
            ref = ref.replace("Ljava/io/FileOutputStream;.write:", "Ljava/io/OutputStream;.write:")
            ref = ref.replace("Ljava/io/FileOutputStream;.flush:", "Ljava/io/OutputStream;.flush:")
            refs[ref] += 1
        for s in re.findall(r'"(?:[^"\\]|\\.)*"', operands):
            refs["str:" + s] += 1
        if opcode.startswith("const") and "string" not in opcode and "class" not in opcode:
            for n in re.findall(r"#(-?\d+)", operands):
                consts[n] += 1
    return opcodes, refs, consts


def main():
    orig = parse(sys.argv[1])
    built = parse(sys.argv[2])
    common = sorted(set(orig) & set(built))
    only_orig = sorted(set(orig) - set(built))
    only_built = sorted(set(built) - set(orig))
    cats = Counter()
    diffs = []
    for name in common:
        o, b = orig[name], built[name]
        no, nb = normalize(o["insns"]), normalize(b["insns"])
        fo, fb = fingerprint(o["insns"]), fingerprint(b["insns"])
        catch_same = Counter(o["catches"]) == Counter(b["catches"])
        if no == nb and catch_same:
            cats["identical-normalized"] += 1
        elif fo == fb and catch_same:
            cats["same-fingerprint-reordered"] += 1
            diffs.append((name, "reordered", len(no), len(nb)))
        elif fo[1] == fb[1] and fo[2] == fb[2] and catch_same:
            cats["same-refs-consts-opcodes-differ"] += 1
            diffs.append((name, "opcodes", len(no), len(nb)))
        else:
            cats["refs-or-consts-or-catches-differ"] += 1
            diffs.append((name, "refs/consts/catches", len(no), len(nb),
                          fo, fb, o["catches"], b["catches"]))
    print(f"orig methods={len(orig)} built methods={len(built)} common={len(common)}")
    print(f"only-orig={len(only_orig)} only-built={len(only_built)}")
    for k in sorted(cats):
        print(f"{k}: {cats[k]} ({cats[k]*100.0/len(common):.1f}% of common)")
    print("\n-- only in orig (non-access$) --")
    print("\n".join(x for x in only_orig if "access$" not in x) or "(none)")
    print("\n-- only in built (non-access$) --")
    print("\n".join(x for x in only_built if "access$" not in x) or "(none)")
    print(f"\n-- access$ synthetic: orig-only={sum('access$' in x for x in only_orig)}"
          f" built-only={sum('access$' in x for x in only_built)}")
    print("\n-- differing common methods --")
    for d in diffs:
        print(d[0], d[1], f"insns orig={d[2]} built={d[3]}")
        if d[1] == "refs/consts/catches":
            fo, fb = d[4], d[5]
            for label, i in (("refs", 1), ("consts", 2)):
                minus = fo[i] - fb[i]
                plus = fb[i] - fo[i]
                if minus:
                    print("   orig-only", label, dict(list(minus.items())[:12]))
                if plus:
                    print("   built-only", label, dict(list(plus.items())[:12]))
            if Counter(d[6]) != Counter(d[7]):
                print("   catches orig", d[6], "built", d[7])


if __name__ == "__main__":
    main()
