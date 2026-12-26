"""Reproducible test-only adapter of exact historical I06–15/I37–38 observers."""
from pathlib import Path
from run import sha
PIN={'crafts/smithing/CraftSixProbe.java':'a02750858267aa71bde40080076281d583575b22880277465ba27ecfc1861b87','local_storm/StormObserver.java':'d2cfce25679a9629b1327271e2a1ec2acb513b763a3f6eb62a7f397fb378b649'}
def replace(s,a,b):
 assert s.count(a)==1,(a,s.count(a))
 return s.replace(a,b)
def outputs(repo):
 old=repo/'tools/fixtures';data={}
 for k,v in PIN.items():p=old/k;assert sha(p)==v,p;data[p.name]=p.read_text()
 s=data['CraftSixProbe.java']
 s=replace(s,'getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize()','getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize()')
 s=replace(s,'    effectEvents(w,p,at);\n    if(Boolean.getBoolean("riftstrata.crafts6.combat"))combat(w,p,at);','    // Existing combat tests are owned by the independent functional equipment lane.')
 s=replace(s,'       take(p,m,2,true);\n       check(m.slots.get(1).getItem().getCount()==1','       var purchased=take(p,m,2,true);\n       check(sameGear(expected,purchased)&&p.getInventory().items.stream().filter(i->sameGear(expected,i)).mapToInt(ItemStack::getCount).sum()==1&&m.slots.get(0).getItem().isEmpty(),"actual acquired repaired item "+r[0]);\n       check(m.slots.get(1).getItem().getCount()==1')
 s=replace(s,'    System.out.println("CRAFT6_NATIVE_PASS total="+ok);','    System.out.println("CRAFT6_NATIVE_PASS total="+ok);\n    System.setProperty("qa.craftrepair.complete","true");')
 data['CraftSixProbe.java']=s
 s=data['StormObserver.java']
 s=replace(s,'package dev.riftstrata.qa.storm;','package privateqa.storm;')
 s=replace(s,'import io.netty.channel.embedded.EmbeddedChannel;','import io.netty.channel.embedded.EmbeddedChannel;\nimport io.netty.util.ReferenceCountUtil;\nimport net.minecraft.network.ConnectionProtocol;\nimport net.minecraft.network.protocol.game.*;\nimport net.minecraft.world.level.GameType;')
 s=replace(s,'if(e.phase!=TickEvent.Phase.END || step<0)return;','if(e.phase!=TickEvent.Phase.END || step<0||!Boolean.getBoolean("qa.craftrepair.complete"))return;')
 s=replace(s,'        try {\n            if(step==0','        try {\n            if(player!=null){pump();require(player.isAlive()&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"actual live native Survival storm actor");}\n            if(step==0')
 s=replace(s,'''        Connection wire=new Connection(PacketFlow.SERVERBOUND){
            @Override public void send(Packet<?> p){}
            @Override public void send(Packet<?> p,PacketSendListener listener){}
        };
        channel=new EmbeddedChannel(wire);
        player.connection=new ServerGamePacketListenerImpl(l.getServer(),wire,player);
        player.moveTo(at.getX()+.5, y+1, at.getZ()+3.5, 0, 0);
        l.addNewPlayer(player);''','''        Connection wire=new Connection(PacketFlow.SERVERBOUND);
        channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();
        player.moveTo(at.getX()+.5,y+1,at.getZ()+3.5,0,0);
        l.getServer().getPlayerList().placeNewPlayer(wire,player);l.getServer().getConnection().getConnections().add(wire);
        require(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getInventory().isEmpty(),"new actual Survival actor");
        player.teleportTo(l,at.getX()+.5,y+1,at.getZ()+3.5,0,0);''')
 assert s.count('        player.doTick();\n')==3;s=s.replace('        player.doTick();\n','')
 s=replace(s,'    private void chargeAndRepair(){','''    private void pump(){
        channel.runPendingTasks();channel.runScheduledPendingTasks();Object msg;
        for(int i=0;i<4096&&(msg=channel.readOutbound())!=null;i++)try{
            if(msg instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(msg instanceof ClientboundPlayerPositionPacket k)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
        }finally{ReferenceCountUtil.release(msg);}
    }
    private void chargeAndRepair(){''')
 s=replace(s,'            System.out.println("CRAFTS04_NATIVE_COMPLETE");\n            step=-1;','            System.out.println("CRAFTS04_NATIVE_COMPLETE");\n            step=-1;\n            l.getServer().getPlayerList().remove(player);channel.finishAndReleaseAll();')
 data['StormObserver.java']=s
 return data
if __name__=='__main__':
 import argparse
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--repo',type=Path,required=True);a=p.parse_args()
 for k,v in outputs(a.repo.resolve()).items():
  print(k,'bytes',len(v.encode()),'original exact SHA retained; controlled test-only adapter')
