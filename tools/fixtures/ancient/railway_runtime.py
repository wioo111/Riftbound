"""Command-driven physical rail probe on an explicitly isolated Forge world."""
import time
CART="riftstrata_ancient_railqa"

def exercise(receipt,send,wait):
    r=receipt["railway"]
    if not r["pass"]:raise ValueError("No usable naturally saved railway")
    left,right=r["terminals"]; gap,torch=r["repair"]; a,b=r["buttons"]
    heading=r["rail_blocks"][0]["state"]["Properties"]["shape"]
    outcome={"scope":"real Vanilla minecart server motion; commands stand in for player placement and pressing; not manual survival",
             "gap_kept_before_repair":False,"repair_powered":False,"outbound":False,"return":False,"events":[]}
    def xyz(q):return " ".join(str(i) for i in q)
    def at(q):return " ".join(str(n+d) for n,d in zip(q,(.5,.0625,.5)))
    def eq(q,state,label):
        token="RAIL_PROBE_"+label
        for relation,value in (("if","OK"),("unless","FAIL")):
            send(f"execute {relation} block {xyz(q)} {state} run say {token}_{value}")
        msg=wait(lambda line:token in line,20)
        outcome["events"].append(msg.strip())
        return token+"_OK" in msg
    def button(q,pressed):
        face=r["button_states"][0 if q==a else 1]["Properties"]["facing"]
        send(f"setblock {xyz(q)} minecraft:stone_button[face=floor,facing={face},powered={str(pressed).lower()}] replace")
    def arrived(q,label):
        token="RAIL_POS_"+label
        send(f"execute positioned {at(q)} if entity @e[type=minecraft:minecart,tag={CART},distance=..1.0] run say {token}_OK")
        send(f"execute positioned {at(q)} unless entity @e[type=minecraft:minecart,tag={CART},distance=..1.0] run say {token}_FAIL")
        msg=wait(lambda line:token in line,20);outcome["events"].append(msg.strip())
        send(f"data get entity @e[type=minecraft:minecart,tag={CART},limit=1] Pos")
        line=wait(lambda line:"entity data:" in line or "No entity was found" in line,20)
        outcome["events"].append(line.strip())
        return token+"_OK" in msg
    def new_cart():
        send(f"kill @e[type=minecraft:minecart,tag={CART}]")
        send(f"summon minecraft:minecart {at(left)} {{Tags:[\"{CART}\"]}}")
        wait(lambda line:"Summoned new Minecart" in line or "Unable to summon" in line,20)
    def launch(q,rail,label):
        button(q,True)
        active=eq(rail,f"minecraft:powered_rail[shape={heading},powered=true]",label)
        time.sleep(1.2);button(q,False);time.sleep(4)
        return active
    try:
        outcome["gap_kept_before_repair"]=eq(gap,"minecraft:air","MISSING_TRACK")
        new_cart()
        outcome["broken_start_powered"]=launch(a,left,"BROKEN_START")
        outcome["broken_did_not_reach_terminal"]=not arrived(right,"BROKEN")
        send(f"setblock {xyz(gap)} minecraft:powered_rail[shape={heading},powered=false] replace")
        send(f"setblock {xyz(torch)} minecraft:redstone_torch replace")
        outcome["repair_powered"]=eq(gap,f"minecraft:powered_rail[shape={heading},powered=true]","REPAIRED_POWER")
        new_cart()
        outcome["outbound_start_powered"]=launch(a,left,"OUTBOUND_START")
        outcome["outbound"]=arrived(right,"OUTBOUND")
        if outcome["outbound"]:
            outcome["return_start_powered"]=launch(b,right,"RETURN_START")
            outcome["return"]=arrived(left,"RETURN")
        outcome["pass"]=all(outcome.get(k,False) for k in ("gap_kept_before_repair","repair_powered","broken_start_powered","broken_did_not_reach_terminal","outbound_start_powered","outbound","return_start_powered","return"))
    finally:
        button(a,False);button(b,False)
        send(f"kill @e[type=minecraft:minecart,tag={CART}]")
    return outcome
