"""Geometry-only Crimson alignment; the real saved palette is the acceptance test."""
SITES={12001:(-512,48,-30),948123:(-288,1312,None),-50119:(-224,-496,None)}
def check(seed,x,z,ax,az,y,shift,any_bias=False):
    qx,qy,qz=(v//4*4 for v in (x,y,z))
    if not -52<=qy<=52: return False
    dx, dz=qx-(ax+shift),qz-(az+shift)
    bias=((seed ^ (qx>>4)*341873128712 ^ (qz>>4)*132897987541 ^ 23841043) & 7)-3
    return all((dx*dx+dz*dz)*45**2+(qy+4+b)**2*34**2<34**2*45**2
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
