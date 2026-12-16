"""Prepare aligned, held-out FLORES-200 devtest probes for both adapters."""
import json
import tarfile
from pathlib import Path

codes = dict(item.split(':') for item in """
af:afr ar:arb_Arab az:azj be:bel_Cyrl bg:bul_Cyrl bn:ben_Beng ca:cat cs:ces cy:cym
da:dan de:deu el:ell_Grek en:eng eo:epo es:spa et:est eu:eus fa:pes_Arab fi:fin fr:fra
ga:gle gl:glg gu:guj_Gujr he:heb_Hebr hi:hin_Deva hr:hrv ht:hat hu:hun id:ind is:isl
it:ita ja:jpn_Jpan ka:kat_Geor kn:kan_Knda ko:kor_Hang ky:kir_Cyrl lt:lit lv:lvs
mk:mkd_Cyrl mr:mar_Deva ms:zsm mt:mlt nb:nob nl:nld no:nob pb:por pl:pol pt:por
ro:ron ru:rus_Cyrl sk:slk sl:slv sq:als sv:swe sw:swh ta:tam_Taml te:tel_Telu
th:tha_Thai tl:tgl tr:tur uk:ukr_Cyrl ur:urd_Arab vi:vie zh:zho_Hans zt:zho_Hant
""".split())
indices = [17, 251, 487, 738, 989]
if __name__ == '__main__':
    probes = {}
    with tarfile.open('flores.tgz') as archive:
        files = {Path(m.name).name:m for m in archive if m.isfile()}
        for key,code in codes.items():
            name = (code if '_' in code else code+'_Latn')+'.devtest'
            lines = archive.extractfile(files[name]).read().decode().splitlines()
            assert len(lines)==1012, (name,len(lines))
            probes[key] = [lines[i] for i in indices]
    Path('src/androidTest/assets/probes.json').write_text(json.dumps(probes))
