"""Extract only a known stopped synthetic save into a new run and retain strict native records."""
from pathlib import Path,PurePosixPath
import hashlib,json,re,sys,zipfile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'far_rift_life'))
from collect_saved_population import read_chunk
from restore_toolchain import digest
def checked_clone(archive,expected,world):
    assert archive.is_file() and not archive.is_symlink() and digest(archive)==expected
    assert not world.exists()
    with zipfile.ZipFile(archive)as z:
        assert len(z.namelist())==len(set(z.namelist()))
        m=json.loads(z.read('archive-sha256-manifest.json'));b=z.read('boot-receipt.json')
        assert hashlib.sha256(b).hexdigest()==m['boot-receipt.json']['sha256']
        rec=json.loads(b);assert rec['bootSaveOnly']and rec['cleanSave']and rec['exitCode']==0
        base='OneJarSynthetic/';required={k for k in m if k.startswith(base)}
        assert required and required=={k for k in z.namelist()if k.startswith(base)}and base+'level.dat'in required
        assert sum(m[k]['bytes']for k in required)<=256*1024**2
        for k in sorted(required):
            v=k[len(base):];q=PurePosixPath(v)
            assert q.as_posix()==v and not q.is_absolute()and '..'not in q.parts and '\\'not in v
            target=world/v;assert target.resolve().is_relative_to(world.resolve())
            data=z.read(k);assert len(data)==m[k]['bytes']and hashlib.sha256(data).hexdigest()==m[k]['sha256']
            if v=='session.lock':continue
            target.parent.mkdir(exist_ok=True,parents=True)
            with target.open('xb')as f:f.write(data)
    return rec
def records(world):
    """Strict whole saved BLOCK palettes/packed arrays and structure start/ref data, all dimensions. No world writes."""
    rows={}
    def h(x):return hashlib.sha256(json.dumps(x,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    for folder in (world/'region',world/'DIM-1/region',world/'DIM1/region',world/'dimensions/riftstrata/far_rift/region'):
        for f in sorted(folder.glob('r.*.*.mca')):
            assert f.is_file()and not f.is_symlink();m=re.fullmatch(r'r\.(-?\d+)\.(-?\d+)\.mca',f.name);assert m
            rx,rz=map(int,m.groups())
            with f.open('rb')as stream:head=stream.read(4096)
            assert len(head)==4096
            for idx in range(1024):
                if head[4*idx:4*idx+4]==b'\x00'*4:continue
                x=rx*32+idx%32;z=rz*32+idx//32;c=read_chunk(folder,x,z)
                assert c is not None
                if c.get('Status')!='minecraft:full':continue
                assert c['xPos']==x and c['zPos']==z and c['DataVersion']==3465
                key=f'{folder.relative_to(world)}:{x},{z}';assert key not in rows
                rows[key]=[h({str(s['Y']):s.get('block_states')for s in c.get('sections',[])}),h(c.get('structures'))]
    assert rows
    return rows
