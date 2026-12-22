#!/usr/bin/env python3
"""Build an opt-in Forge observer against an official-mapped candidate. Outputs never go into mods for distribution."""
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile

here=Path(__file__).resolve().parent
jdk,mapped,tools,out=map(lambda p:Path(p).resolve(),sys.argv[1:])
tools_cp=[tools/x for x in json.loads((tools/'classpath.json').read_text())]
cp=os.pathsep.join(map(str,[mapped,*tools_cp]))
out.mkdir(parents=True,exist_ok=False)
classes=out/'classes'
classes.mkdir()
subprocess.run([jdk/'javac','-J-Xmx180m','-J-XX:ActiveProcessorCount=1','--release','17',
                '-cp',cp,'-d',classes,here/'WayfindingObserver.java'],check=True)
raw=out/'mapped.jar'
with zipfile.ZipFile(raw,'w',zipfile.ZIP_DEFLATED) as archive:
    archive.write(here/'mods.toml','META-INF/mods.toml')
    for f in classes.rglob('*.class'):
        archive.write(f,f.relative_to(classes))
cmd=[jdk/'java','-Xmx180m','-XX:ActiveProcessorCount=1','-jar',tools/'tools/FART-1.0.2.jar',
     '--input',raw,'--output',out/'PRIVATE-qa-wayfinding.jar','--names',tools/'tools/output.tsrg','--threads','1']
for f in tools_cp:
    cmd.extend(('--lib',f))
subprocess.run(cmd,check=True)
