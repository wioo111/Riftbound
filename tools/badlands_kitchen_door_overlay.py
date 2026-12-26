"""Production-only native door pair at the existing western kitchen opening.
The independently approved art snapshot remains immutable. No seed/terrain logic.
"""
import hashlib,struct
ART_GRID='18bae6361712ba973602e7cc36f1fea9be4f630f14c2be110b0f4ac3f37b65b6'
ART_PALETTE='4555d97c5ed7580638ae7a2b3a5e5d925f0a1a6d7dc8a752e4631b58d5135b84'
BASE_SOLIDS=2361490
DOORS={
 (78,35,102):'spruce_door:facing=west,half=lower,hinge=right,open=true,powered=false',
 (78,36,102):'spruce_door:facing=west,half=upper,hinge=right,open=true,powered=false',
 (78,35,103):'spruce_door:facing=west,half=lower,hinge=left,open=true,powered=false',
 (78,36,103):'spruce_door:facing=west,half=upper,hinge=left,open=true,powered=false',
}
def sha(b):return hashlib.sha256(b).hexdigest()
def offset(x,y,z):return ((x*224+z)*112+y)*2
def apply(raw,palette):
    assert sha(raw)==ART_GRID and sha(palette)==ART_PALETTE
    assert len(raw)==224*224*112*2
    names=palette.decode().splitlines();assert names[0]=='air'
    def cell(x,y,z):return names[struct.unpack_from('<H',raw,offset(x,y,z))[0]]
    assert all(cell(78,y,z)=='air' for z in (102,103)for y in (35,36,37))
    assert all(cell(78,34,z)=='oak_planks'for z in(102,103))
    assert all(cell(x,y,z)=='air' for x in (77,79)for z in (102,103)for y in (35,36,37))
    assert all(cell(78,y,z)=='mud_bricks'for z in (101,104)for y in (35,36))
    assert all(state not in names for state in DOORS.values())
    result=bytearray(raw)
    for i,(pos,state) in enumerate(DOORS.items(),len(names)):
        assert struct.unpack_from('<H',raw,offset(*pos))[0]==0
        struct.pack_into('<H',result,offset(*pos),i)
    extended=palette+('\n'.join(DOORS.values())+'\n').encode()
    meta={'artGridSHA':ART_GRID,'artPaletteSHA':ART_PALETTE,'productionOverlay':[
        {'position':list(pos),'before':'air','after':state}for pos,state in DOORS.items()]}
    return bytes(result),extended,meta
