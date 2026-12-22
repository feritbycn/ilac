#!/usr/bin/env python3
"""Build the offline catalogue from TİTCK's official workbook (requires openpyxl).
Age rules are limited to reviewed product-specific KÜB/KT documents, never inferred.
"""
import csv, sys, unicodedata
from pathlib import Path
import openpyxl

SOURCES = {
    'calpol_child': 'https://titck.gov.tr/storage/Archive/2024/kubKtAttachments/kubtemiz_65075bb4-040b-48e0-86f1-932205ce52d2.pdf',
    'calpol_both': 'https://titck.gov.tr/storage/Archive/2024/kubKtAttachments/kttemiz_7da318bd-561d-4054-8285-f8d59bc3c49e.pdf',
    'parol': 'https://www.titck.gov.tr/storage/Archive/2020/kubKtAttachments/T%C4%B0TCK%20Onayl%C4%B1%20K%C3%9CB%20PAROL%20500%20MG%20TB.pdf_db56edeb-d5f3-43be-8604-4770b34cc62f.pdf',
    'toledak': 'https://titck.gov.tr/storage/Archive/2025/kubKtAttachments/yaynlanacaktoledak1312ktrevAruhsatkesimonayli_07_11_2025.pdf',
    'arveles': 'https://titck.gov.tr/storage/Archive/2026/kubKtAttachments/UYGUNKTARVELESIMIV_09_03_2026.pdf',
    'dolven': 'https://www.titck.gov.tr/storage/Archive/2026/kubKtAttachments/DolvenKBONAY_18_05_2026.pdf',
    'ibufen': 'https://www.titck.gov.tr/storage/Archive/2024/kubKtAttachments/IBUFEFENKBSON_488fff88-695c-4984-b44a-44fabc20fe01.pdf',
    'pedifen': 'https://titck.gov.tr/storage/Archive/2022/kubKtAttachments/PEDFEN100mg5mlpediatrikurupKB_20e260f1-e32c-49c4-a911-ae914a483705.pdf',
    'aferin_zero': 'https://www.titck.gov.tr/storage/Archive/2023/kubKtAttachments/AFERNDZELTKB_39819a03-970f-4b3d-98ad-607d43e8696f.pdf',
    'arveles_tablet': 'https://www.titck.gov.tr/storage/Archive/2026/kubKtAttachments/UYGUNKBARVELESTABLET_24_02_2026.pdf',
    'lenatu': 'https://titck.gov.tr/storage/Archive/2026/kubKtAttachments/Lenatu10mgKTonay_15d111cb-37c6-4d8b-8e10-282ea0473d6a.pdf',
}
# Conservative app filters, not a prescription: the child CALPOL form has
# a special case for a 2-month-old after vaccination, so do not automatically
# allow that age group. CALPOL 6 PLUS KT says over age six; require 73+ months.
rules = {}
def rule(barcodes, prefix, age, min_m, max_m, src):
    for b in barcodes:
        rules[b] = (prefix, age, str(min_m), str(max_m), SOURCES[src])
rule(['8699522705009'], 'CALPOL SUSPANSIYON', 'CHILD', 3, 71, 'calpol_child')
rule(['8699522705160'], 'CALPOL 6 PLUS 250 MG', 'BOTH', 73, -1, 'calpol_both')
rule(['8699717010109','8699717010093'], 'PAROL 500 MG TABLET', 'BOTH', 72, -1, 'parol')
rule(['8680150090261','8680150090278','8680150090285'], 'TOLEDAK FORT 400 MG', 'ADULT', 216, -1, 'toledak')
rule(['8699832750027','8699832750034','8699832750010'], 'ARVELES 50 MG/2 ML', 'ADULT', 216, -1, 'arveles')
# Despite the pediatric syrup name the KÜB includes adult administration.
# Age filtering is not a weight/contraindication check; professional confirmation remains required.
rule(['8683060570021','8683060570038'], 'DOLVEN 100 MG/5 ML PEDIYATRIK SURUP', 'BOTH', 6, -1, 'dolven')
rule(['8699548570759'], 'IBUFEN 100 MG/5 ML 100 ML PEDIATRIK SURUP', 'BOTH', 6, -1, 'ibufen')
rule(['8699717570016'], 'PEDIFEN 100 MG 100 ML SURUP', 'BOTH', 6, -1, 'pedifen')
rule(['8699570570246'], 'A-FERIN ZERO 120 MG/5 ML PEDIATRIK SURUP', 'CHILD', 3, 71, 'aferin_zero')
rule(['8699832090055','8699832090284'], 'ARVELES 25 MG FILM KAPLI TABLET', 'ADULT', 216, -1, 'arveles_tablet')
rule(['8699650151280'], 'LENATU 10 MG', 'ADULT', 216, -1, 'lenatu')

def clean(value):
    return ' '.join(str(value if value is not None else '').split())
def norm(value):
    return ''.join(c for c in unicodedata.normalize('NFD', value.upper().replace('İ','I')) if unicodedata.category(c) != 'Mn')
def barcode(value):
    if isinstance(value,float) and value.is_integer(): return str(int(value))
    return clean(value)
wb = openpyxl.load_workbook(sys.argv[1],read_only=True,data_only=True)
dest = Path(sys.argv[2]) if len(sys.argv)>2 else Path('app/src/main/assets/drug_catalog.tsv')
dest.parent.mkdir(parents=True, exist_ok=True)
rows=[]
used=set()
for i,r in enumerate(wb.worksheets[0].iter_rows(min_row=3,values_only=True),3):
    if not isinstance(r[0],(int,float)) or not clean(r[2]): continue
    b,name,ingredient=barcode(r[1]),clean(r[2]),clean(r[3])
    status='ACTIVE' if r[11] in (0,'0') else 'SUSPENDED' if r[11] in (1,2,3,'1','2','3') else 'UNKNOWN'
    a,lo,hi,source='UNKNOWN','-1','-1',''
    if status=='ACTIVE' and b in rules:
        prefix,a0,l0,h0,s0=rules[b]
        if norm(name).startswith(norm(prefix)):
            a,lo,hi,source=a0,l0,h0,s0
    rid='r:'+b if b and b not in used else 'r:row'+str(i)
    used.add(b)
    rows.append((rid,name,ingredient,b,status,a,lo,hi,source))
for i,r in enumerate(wb.worksheets[1].iter_rows(min_row=3,values_only=True),3):
    if isinstance(r[0],(int,float)) and clean(r[2]):
        rows.append(('allergen:'+str(i),clean(r[2]),clean(r[5]),barcode(r[1]),'SPECIAL','UNKNOWN','-1','-1',''))
for i,r in enumerate(wb.worksheets[2].iter_rows(min_row=3,values_only=True),3):
    if isinstance(r[0],(int,float)) and clean(r[1]):
        rows.append(('radio:'+str(i),clean(r[1]),clean(r[3]),'','SPECIAL','UNKNOWN','-1','-1',''))
rows.sort(key=lambda r:(norm(r[1]),r[0]))
with dest.open('w',encoding='utf-8',newline='') as output:
    for row in rows:
        assert all('\t' not in x and '\n' not in x and '\r' not in x for x in row)
        output.write('\t'.join(row)+'\n')
from collections import Counter
print(len(rows),'records;',dict(Counter(r[4] for r in rows)),'age rules:',dict(Counter(r[5] for r in rows)))
assert len({r[0] for r in rows})==len(rows)
