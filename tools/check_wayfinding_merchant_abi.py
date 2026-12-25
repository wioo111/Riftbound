#!/usr/bin/env python3
"""Read the official Forge 47.3.0 mapped classfiles. Does not load Java or bootstrap Forge."""
import argparse, struct, zipfile
from pathlib import Path
class Reader:
    def __init__(self,data): self.b=memoryview(data);self.i=0
    def take(self,n):
        out=self.b[self.i:self.i+n];self.i+=n
        if len(out)!=n:raise ValueError("short classfile")
        return bytes(out)
    def u(self,n):return int.from_bytes(self.take(n),'big')
class Klass:
    def __init__(self,data):
        r=Reader(data)
        assert r.u(4)==0xcafebabe
        r.take(4);n=r.u(2);cp=[None]*n;i=1
        while i<n:
            t=r.u(1)
            if t==1:cp[i]=r.take(r.u(2)).decode('utf-8','replace')
            elif t in (3,4):r.take(4)
            elif t in (5,6):r.take(8);i+=1
            elif t in (7,8,16,19,20):cp[i]=(t,r.u(2))
            elif t in (9,10,11,12,17,18):cp[i]=(t,r.u(2),r.u(2))
            elif t==15:r.take(3)
            else:raise ValueError(t)
            i+=1
        self.cp=cp;r.take(4);self.parent=cp[cp[r.u(2)][1]]
        r.take(2*r.u(2));self.methods={}
        for group in (0,1):
            for _ in range(r.u(2)):
                flags=r.u(2);name=cp[r.u(2)];desc=cp[r.u(2)];code=b''
                for _ in range(r.u(2)):
                    attr=cp[r.u(2)];raw=r.take(r.u(4))
                    if attr=='Code':
                        x=Reader(raw);x.take(4);code=x.take(x.u(4))
                if group:self.methods[name,desc]=(flags,code)
    def calls(self,name,desc):
        code=self.methods[name,desc][1];p=0;out=[]
        while p<len(code):
            op=code[p];anchor=p;p+=1
            if op in (0xb6,0xb7,0xb8,0xb9):
                idx=int.from_bytes(code[p:p+2],'big');_,cl,nt=self.cp[idx]
                _,n,d=self.cp[nt];out.append((self.cp[self.cp[cl][1]],self.cp[n],self.cp[d]))
            if op==0xaa or op==0xab:
                p+=(4-p%4)%4;p+=4
                if op==0xaa:
                    a,b=struct.unpack_from('>ii',code,p);p+=8+4*(b-a+1)
                else:
                    n=struct.unpack_from('>i',code,p)[0];p+=4+8*n
            elif op==0xc4:p+=5 if code[p]==0x84 else 3
            elif op in (0x10,0x12,0xa9,0xbc) or 0x15<=op<=0x19 or 0x36<=op<=0x3a:p+=1
            elif op in (0x11,0x13,0x14,0x84,0xbb,0xbd,0xc0,0xc1,0xc6,0xc7) or 0x99<=op<=0xa8 or 0xb2<=op<=0xb8:p+=2
            elif op==0xc5:p+=3
            elif op in (0xb9,0xba,0xc8,0xc9):p+=4
            if p<=anchor or p>len(code):raise ValueError("invalid bytecode offset")
        return out
def main():
    ap=argparse.ArgumentParser();ap.add_argument('mapped_jar',type=Path);args=ap.parse_args()
    with zipfile.ZipFile(args.mapped_jar) as z:
        inv='net/minecraft/world/inventory/';item='net/minecraft/world/item/';P='Lnet/minecraft/world/entity/player/Player;';I='L'+item+'ItemStack;';T='Lnet/minecraft/nbt/CompoundTag;'
        def cls(p):return Klass(z.read(p+'.class'))
        slot=cls(inv+'Slot');result=cls(inv+'MerchantResultSlot');menu=cls(inv+'MerchantMenu')
        offer=cls(item+'trading/MerchantOffer');stack=cls(item+'ItemStack')
        assert result.parent==inv+'Slot'
        pick=('mayPickup','('+P+')Z');quick=('quickMoveStack','('+P+'I)'+I)
        assert pick in slot.methods and pick not in result.methods and ('getItem','()'+I) in slot.methods
        assert ('<init>','('+T+')V') in offer.methods and ('createTag','()'+T) in offer.methods
        assert ('save','('+T+')'+T) in stack.methods
        calls=menu.calls(*quick)
        move=[i for i,(_,n,_) in enumerate(calls) if n=='moveItemStackTo']
        take=[i for i,(_,n,_) in enumerate(calls) if n=='onTake']
        assert move and take and min(move)<max(take)
        tcalls=result.calls('onTake','('+P+I+')V')
        assert any(cl==item+'trading/MerchantOffer' and n=='take' for cl,n,_ in tcalls)
        # Above the build ceiling the native Level returns VOID_AIR; Forge's actual breathing hook checks
        # the eye's block for BUBBLE_COLUMN before deciding whether to consume/refill the player's air supply.
        def reads_static(c,m,owner,field):
            for i,row in enumerate(c.cp):
                if not isinstance(row,tuple) or row[0]!=9:continue
                _,cl,nt=row;_,n,d=c.cp[nt]
                if c.cp[c.cp[cl][1]]==owner and c.cp[n]==field and bytes([0xb2])+i.to_bytes(2,'big') in c.methods[m][1]:return True
            return False
        blocks='net/minecraft/world/level/block/Blocks';level=cls('net/minecraft/world/level/Level');events=cls('net/minecraftforge/common/ForgeHooks')
        assert reads_static(level,next(m for m in level.methods if m[0]=='getBlockState'),blocks,'VOID_AIR')
        breath=next(m for m in events.methods if m[0]=='onLivingBreathe')
        assert reads_static(events,breath,blocks,'BUBBLE_COLUMN') and all(name in [x[1] for x in events.calls(*breath)] for name in ('getEyeY','getBlockState','canBreathe','canRefillAir','setAirSupply'))
        print('PASS pinned native binary: build ceiling air and Forge eye-in-bubble breathing branch; not a swimming trial.')
        # LootContext ORIGIN and a resident open container are not alone proof of native initial fill.
        base='net/minecraft/world/level/storage/loot/'
        fill=('fill','(Lnet/minecraft/world/Container;L'+base+'LootParams;J)V');unpack='('+P+')V'
        native_table=cls(base+'LootTable')
        assert [k for k in native_table.methods if k[1]==fill[1]]==[fill]
        for owner,name in [('net/minecraft/world/level/block/entity/RandomizableContainerBlockEntity','unpackLootTable'),('net/minecraft/world/entity/vehicle/ContainerEntity','unpackChestVehicleLootTable')]:
            owner_class=cls(owner);assert [k for k in owner_class.methods if k[1]==unpack]==[(name,unpack)]
            assert owner_class.calls(name,unpack).count((base+'LootTable',*fill))==1
        brush=cls('net/minecraft/world/level/block/entity/BrushableBlockEntity')
        brush_sig='(J'+P+'Lnet/minecraft/core/Direction;)Z';get_sig='(Lnet/minecraft/world/level/storage/loot/LootParams;J)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;'
        assert [m for m,v in brush.methods.items() if v[0]&1 and m[1] in (unpack,brush_sig)]==[('brush',brush_sig),('unpackLootTable',unpack)]
        assert (('net/minecraft/world/level/block/entity/BrushableBlockEntity','unpackLootTable',unpack) in brush.calls('brush',brush_sig))
        assert brush.calls('unpackLootTable',unpack).count((base+'LootTable','getRandomItems',get_sig))==1
        # Exact native field read/write order: vanilla does not clear the sealed loot-table ID until after
        # evaluating the actual archaeology loot; the narrow guard is allowed to inspect it without unpacking.
        def member_op(k,method,owner,name,opcode):
            code=k.methods[method][1]
            for i,row in enumerate(k.cp):
                if not isinstance(row,tuple) or row[0] not in (9,10):continue
                _,cl,nt=row;_,n,d=k.cp[nt]
                if k.cp[k.cp[cl][1]]==owner and k.cp[n]==name:
                    pos=code.find(bytes([opcode])+i.to_bytes(2,'big'))
                    if pos!=-1:return pos
            return -1
        unpack_method=('unpackLootTable',unpack);owner='net/minecraft/world/level/block/entity/BrushableBlockEntity'
        evaluated=member_op(brush,unpack_method,base+'LootTable','getRandomItems',0xb6)
        sealed_clear=member_op(brush,unpack_method,owner,'lootTable',0xb5)
        assert 0<=evaluated<sealed_clear
        nested=cls(base+'entries/LootTableReference')
        assert any((base+'LootTable','getRandomItemsRaw','(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V') in nested.calls(*m) for m in nested.methods)
        print('PASS actual Forge archaeology method ABI and nested raw loot only; physical brushing not run.')
        print('PASS actual Forge bytecode: exact native randomizable-container and chest-cart unpack each directly call the same unique LootTable.fill descriptor; no transformed class or JVM needed for this static check.')
        normal=cls(inv+'AbstractContainerMenu')
        assert any(any(n=='mayPickup' for _,n,_ in normal.calls(*m)) for m in normal.methods if m[0]=='doClick')
    print('PASS actual mapped Forge bytecode: inherited mayPickup and vanilla doClick; quickMoveStack moves before onTake; MerchantOffer.take consumes; native price/stock copy ABI. Static binary evidence only.')
if __name__=='__main__':main()
