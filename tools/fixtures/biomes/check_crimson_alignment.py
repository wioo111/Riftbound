"""Geometry-only Crimson alignment; the real saved palette is the acceptance test."""
SITES={12001:(-512,48,-30),948123:(-288,1312,None),-50119:(-224,-496,None)}
def check(seed,x,z,ax,az,y,shift,any_bias=False,center=-4):
    qx,qy,qz=(v//4*4 for v in (x,y,z))
    if not -52<=qy<=52: return False
    dx, dz=qx-(ax+shift),qz-(az+shift)
    bias=((seed ^ (qx>>4)*341873128712 ^ (qz>>4)*132897987541 ^ 23841043) & 7)-3
    return all((dx*dx+dz*dz)*45**2+(qy-center+b)**2*34**2<34**2*45**2
               for b in (range(-3,5) if any_bias else [bias]))
for seed,(x,z,y) in SITES.items():
    print(f"seed {seed} published pre-v0.13 start=({x},{z})")
    for sx,sz in ((1,1),(1,-1),(-1,1),(-1,-1)):
        guaranteed=[h for h in range(-64,64) if check(seed,x+15*sx,z+15*sz,x,z,h,0,True)]
        measured=None if y is None else check(seed,x+15*sx,z+15*sz,x,z,y,0)
        print(f"  (+/- rotation: {sx:+},{sz:+}) standing-Y interval guaranteed across edge jitter: "
              f"{min(guaranteed)}..{max(guaranteed)}; measured candidate geometry={measured}")
assert not check(12001,-527,33,-512,48,-30,8)
assert check(12001,-527,33,-512,48,-30,0)

# Quart coordinates calculated from the exact standing points in saved runs.
# Feed their quart origins directly into the geometry; no live client assertion here.
ALIGNED_OBSERVED=(
    (12001,(-512,48),(-132,-8,8),True),
    (948123,(-288,1312),(-69,-11,331),False),
    (-50119,(-224,-496),(-53,-9,-121),True),
)
for seed,(ax,az),(qx,qy,qz),before in ALIGNED_OBSERVED:
    actual_before=check(seed,qx*4,qz*4,ax,az,qy*4,0)
    actual_after=check(seed,qx*4,qz*4,ax,az,qy*4,0,center=-16)
    assert (actual_before,actual_after)==(before,True),(seed,actual_before,actual_after)
    assert check(seed,ax,az,ax,az,0,0,True,center=-16),"Stock Y=0 locate would miss anchored pocket"
    print(f"{seed} archived hall quart {(qx,qy,qz)} center -4 → -16: {actual_before} → {actual_after}")
