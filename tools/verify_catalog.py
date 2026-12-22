#!/usr/bin/env python3
"""Verify the packaged TİTCK snapshot. Run from any directory with Python 3."""
from pathlib import Path
from collections import Counter

path=Path(__file__).resolve().parents[1]/"app/src/main/assets/drug_catalog.tsv"
rows=[line.split("\t") for line in path.read_text(encoding="utf-8").splitlines()]
assert len(rows)==23618
assert all(len(r)==9 and r[0] and r[1] for r in rows)
assert len({r[0] for r in rows})==len(rows)
assert Counter(r[4] for r in rows)=={"ACTIVE":22469,"SUSPENDED":843,"SPECIAL":305,"UNKNOWN":1}
assert Counter(r[5] for r in rows)=={"UNKNOWN":23600,"ADULT":9,"BOTH":7,"CHILD":2}
assert all(r[4]=="ACTIVE" and r[8].startswith("https://") for r in rows if r[5]!="UNKNOWN")
print("Katalog doğrulandı:",len(rows),"benzersiz kayıt; 18 belgeli yaş kuralı.")
