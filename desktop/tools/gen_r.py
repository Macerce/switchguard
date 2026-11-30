"""strings/values/*.xml anahtarlarından R.kt üretir: telefondan taşınan arayüz kodu R.string.x kimliklerini aynen kullanır.

Kimlikler Int'tir (telefondaki gibi); RKeys kimliği metin anahtarına çevirir. Yeni metin eklendikçe yeniden çalıştırın:
    python tools/gen_r.py
"""
import glob
import os
import re

here = os.path.dirname(os.path.abspath(__file__))
res = os.path.join(here, '..', 'src', 'main', 'resources', 'strings', 'values')
out = os.path.join(here, '..', 'src', 'main', 'kotlin', 'com', 'macerce', 'switchguard', 'R.kt')

strings, plurals, arrays = set(), set(), set()
for f in sorted(glob.glob(os.path.join(res, '*.xml'))):
    s = open(f, encoding='utf-8').read()
    strings |= set(re.findall(r'<string name="([^"]+)"', s))
    plurals |= set(re.findall(r'<plurals name="([^"]+)"', s))
    arrays |= set(re.findall(r'<string-array name="([^"]+)"', s))
S, P, A = sorted(strings), sorted(plurals), sorted(arrays)


def obj(name, keys, base):
    body = '\n'.join(f'        const val `{k}` = {base + i}' for i, k in enumerate(keys))
    return f'    object {name} {{\n{body}\n    }}\n'


def arr(name, keys):
    return f'    val {name}: Array<String> = arrayOf(\n' + ''.join(f'        "{k}",\n' for k in keys) + '    )\n'


text = (
    '// Üretildi: tools/gen_r.py — elle düzenlemeyin.\n'
    '@file:Suppress("ObjectPropertyName", "ClassName", "unused")\n\n'
    'package com.macerce.switchguard\n\n'
    '/**\n'
    ' * Telefondaki R sınıfının masaüstü karşılığı: telefondan taşınan arayüz kodu `R.string.x` kimliklerini aynen\n'
    ' * kullanır; kimlik [RKeys] ile metin anahtarına çevrilir (bkz. ui/PhoneShim.kt).\n'
    ' */\n'
    'object R {\n' + obj('string', S, 0) + obj('plurals', P, 100_000) + obj('array', A, 200_000) + '}\n\n'
    'object RKeys {\n' + arr('strings', S) + arr('plurals', P) + arr('arrays', A) +
    '    fun key(id: Int): String = when {\n'
    '        id >= 200_000 -> arrays[id - 200_000]\n'
    '        id >= 100_000 -> plurals[id - 100_000]\n'
    '        else -> strings[id]\n'
    '    }\n\n'
    '    /** Metin anahtarının kimliği (masaüstü kodundan telefon koduna anahtar verirken). */\n'
    '    fun id(key: String): Int = strings.binarySearch(key).takeIf { it >= 0 }\n'
    '        ?: plurals.binarySearch(key).takeIf { it >= 0 }?.plus(100_000)\n'
    '        ?: error("unknown string key: $key")\n'
    '}\n'
)
open(out, 'w', encoding='utf-8', newline='\n').write(text)
print(len(S), len(P), len(A))
