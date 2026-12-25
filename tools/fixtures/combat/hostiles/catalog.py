"""Current 35 non-boss source roster, with old graphical roster as identity control only."""
from pathlib import Path
import argparse,csv,json,hashlib,subprocess
# id; registry source class; actual AI class; disposition; intended test trigger; real native attack route; tell/phase; raw source value; habitat
DATA='''wendigo;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;normal survival visible open route at >4 blocks;Charger.release / swept movement / hitNear 1.75;24t announce and branch/breath/impact;9;land
wraith;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;visible player ordinary dry passage;Hunt timed hitNear 2.48 + manifestation gate;22t announce + manifest;7;land
coffin_revenant;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;visible player front and axe/fire shield-break controls;timed hitNear / armor mitigation response;16t announce, break_axe and break_fire;8;land
werewolf;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;visible player clear charge path;Charger swept pursuit and hitNear;17t howl/growl and release;9;land
mimic;wildlife/LongNightCreatures;wildlife/LongNightBeast;conditional;visible player plus real footstep/exposed disguise;timed hitNear and disguise/retarget;22t announce / reveal;7;land
night_hag;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;visible player or defined glass-only traversal, other barriers stop;indirectMagic and slowness30t;28t hum/basket/curse;5;land
 drowner;wildlife/LongNightCreatures;wildlife/LongNightBeast;conditional;water-edge and swimming player;hitNear2.8 then authored motion;18t alert;7;water_edge
shriek_wraith;wildlife/LongNightCreatures;wildlife/LongNightBeast;hostile;near player and isolated/one allied response trials;recruit or close hitNear2.3;30t inhale / scream;5;land
star_deer;riftlife/RiftLife;riftlife/StarDeer;passive;grazing and bank drinking, no forced hostility;no ordinary damaging AI;feeding/rest/avoid;N/A;land
crystal_butterfly;riftlife/RiftLife;riftlife/CrystalButterfly;passive;flower and perch behavior;no ordinary damaging AI;wing/perch;N/A;air
floating_whale;riftlife/RiftLife;riftlife/FloatingWhale;passive;unobstructed natural movement;no ordinary damaging AI;tail/body/age;N/A;air
rock_shell;riftlife/RiftLife;riftlife/RockShell;passive;approach and actual threat reaction;defensive guard damage multiplier .55, no ordinary melee target;retreat/shell;N/A;land
rift_hound;riftlife/RiftLife;riftlife/RiftHound;hostile;visible clear approach;RiftPounceGoal native doHurtTarget;actual pounce/windup and recovery;6;land
void_eel;riftlife/RiftLife;riftlife/VoidEel;hostile;unobstructed air and height matched player;windup then strike <=1.45 doHurtTarget;15t native windup;7;air
lost_sentinel;riftlife/RiftLife;riftlife/LostSentinel;hostile;in-range ordinary visible player;Strike native doHurtTarget on range and committed match;8t STATE WINDUP;7 armor3;land
court_guard;riftlife/RiftLife;riftlife/CourtGuard;conditional;within4.5 wake / near player or local bell;HeavyStrike native doHurtTarget in cone;STATE awake and WINDUP then STAGGER;8 armor5;land
copper_sentinel;ancient/AncientMobContent;ancient/CopperSentinel;conditional;ordinary walking, no crouch, within8 movement sensory range;native doHurtTarget on strike-axis dot>=.65;WARNING then exact pose sequence;7 armor2;land
ruin_scavenger;ancient/AncientMobContent;ancient/RuinScavenger;passive;normal arrival/retreat;no usual attack target;avoid/forage;N/A;land
silent_miner;wildlife/WildCreatures;wildlife/SilentMiner;conditional;within3.2 uncrouched LOS;ordinary vanilla MeleeAttackGoal only after visual setTarget;hearing investigation separate and never selects emitter;6;land
bell_keeper;wildlife/WildCreatures;wildlife/BellKeeper;hostile;ordinary near player no artificial alert, additional local ally scenario;BellMelee native guarded doHurtTarget and noninfinite BellRun;8t windup action/alert;6;land
iron_mask_prisoner;wildlife/WildCreatures;wildlife/IronMaskPrisoner;hostile;near player doorway / exposed restrained approach;BoundMelee native attack + axe impact defense interaction;telegraphed approach then vanilla melee;8;land
ash_feather_hunter;wildlife/WildCreatures;wildlife/AshFeatherHunter;hostile;ordinary LOS at midrange;real AbstractArrow base3.25 speed1.85 spread3.5;12t draw then release and42t reload;projectile base3.25;land
acid_beetle;wildlife/WildCreatures;wildlife/AcidBeetle;hostile;actual visible spit and real player-credit death rupture;LOS splash native mobAttack;16t vent warning plus rupture phase;6 attribute, use actual acid method values;land
stele_bearer;wildlife/WildCreatures;wildlife/SteleBearer;hostile;visible player front/back attack choices;ordinary MeleeAttackGoal and guard incoming .22;action on guarded attack, grave behavior;8;land
lampless_watchman;wildlife/WildCreatures;wildlife/LamplessWatchman;hostile;ordinary dark player route;native vanilla melee + investigation;listen cue distinct;6;land
bone_stitcher;wildlife/WildCreatures;wildlife/BoneStitcher;hostile;visible near player;Leap native doHurtTarget;alert, leap, recovery;7;land
red_clad_ghost;wildlife/WildCreatures;wildlife/RedCladGhost;conditional;look away vs look at / close visible;native melee when eligible, shift behavior;listen alert and unwatched phase;7;land
corpse_dog;wildlife/WildCreatures;wildlife/CorpseDog;hostile;visible player and separate carrion/ally context;Bite native doHurtTarget, only committed reachable target;8t pose BITE_WINDUP/growl then recovery12;6;land
crag_burrower;underground/UndergroundEcology;underground/CragBurrower;conditional;ground movement and real diggable source, nearby prey;AmbushGoal native doHurtTarget only outside burrow;dig/pounce and native collision;6;land
corrosion_wing;underground/UndergroundEcology;underground/CorrosionWing;hostile;clear air near roof with LOS;native swept dive damage and recovery;ORBIT/PERCHED/UNFOLD/recovery phase;6;air
blood_sac_crawler;underground/UndergroundEcology;underground/BloodSacCrawler;passive;normal contact and host forage/flee after attack;Spider combat goals explicitly omitted;FLEEING/TENSING/FORAGING;N/A;land
crimson_hunter;underground/UndergroundEcology;underground/CrimsonHunter;hostile;real player on compatible low floor and clear pounce;RayFlight.strike swept +3 vs original prey base;Pounce WARN_TICKS etc;4 base+3 player;land
lantern_jelly;abyss/AbyssEcology;abyss/LanternJelly;passive;actual dark water, flee if threat;no direct ordinary attack;rest/avoid;N/A;water
abyss_stalker;abyss/AbyssEcology;abyss/AbyssStalker;hostile;normal fully wet player and open source 27 samples;Hunt circling, warning, rush and doHurtTarget;phase WARNING + RUMBLE pitch.92;7;water
wreck_hermit;abyss/AbyssEcology;abyss/WreckHermit;conditional;actual submerged player within2.8 horizontally with valid floor/LOS;withdraw-shell windup-claw once doHurtTarget;CLAW cue pitch1.32 and PHASE4→5;3 base;water'''
DROP_EVENT={"star_deer":"raw_venison 1..2 player-credit; delayed player fire cooks","abyss_stalker":"raw_shark 1..3 player-credit; delayed player fire cooks","void_eel":"raw_eel 1..2 player-credit; delayed player fire cooks","wreck_hermit":"raw_crab 1..2 player-credit; delayed player fire cooks","rock_shell":"rock_shell_fragment 1..3 direct player-credit","ruin_scavenger":"rusted_iron_parts 1..2 direct player-credit","copper_sentinel":"rusted_iron_parts 1..2 OR scrap_copper_parts 1..3 direct player-credit"}
def drops(loot,i,root):
    tables=[]
    if loot.exists():
        pools=json.loads(loot.read_text()).get("pools",[])
        for pool in pools:
            tables.append(dict(rolls=pool.get("rolls"),entries=[e.get("name")for e in pool.get("entries",[])],conditions=pool.get("conditions",[])))
    event=DROP_EVENT.get(i)
    if event:
        source=root/'src/main/java/dev/riftstrata/world/crafts/CraftsMaterials.java';assert 'void drops(LivingDropsEvent e)'in source.read_text();event='CraftsMaterials.drops: '+event+'; doMobLoot and duplicate suppression; bounded Looting 0..3'
    return json.dumps(dict(nativePools=tables,customDrop=event,emptyDirect=not tables),ensure_ascii=False,sort_keys=True,separators=(',',':'))

def main(root,out):
    src=root/'src/main/java/dev/riftstrata/world';hist=root/'docs/world/immersion/35-native-client-71f81f79/results-observed.json';h=json.loads(hist.read_text())
    actual={r['id']for r in h['species']};rows=[]
    for text in DATA.splitlines():
        i,reg,cls,kind,trigger,attack,warning,number,habitat=text.strip().split(';');regp=src/(reg+'.java');clsp=src/(cls+'.java');assert '"'+i+'"'in regp.read_text() and clsp.is_file(),(i,regp,clsp)
        loot=root/'src/main/resources/data/riftstrata/loot_tables/entities'/(i+'.json')
        rows.append([i,reg+'.java',cls+'.java',kind,trigger,attack,warning,number,habitat,'present:'+str(loot.relative_to(root)) if loot.exists() else 'no direct entity table; inspect actual native custom drops',drops(loot,i,root),'UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED','UNMEASURED'])
    assert len(rows)==35 and {r[0]for r in rows}==actual
    with out.open('x',newline='')as f:w=csv.writer(f,lineterminator='\n');w.writerow(['id','registration_source','behavior_source','disposition','actual_trigger','native_damage_path','authored_warning','source_attack_values','test_habitat','direct_loot_source','actual_drop_contract','acquisition','windup','intersection','attack_attempt','pre_armor','actual_hp','shield','invulnerability_rejection','credited_loot_pickup']);w.writerows(rows)
    counts={k:sum(r[3]==k for r in rows)for k in ('hostile','conditional','passive')};probe={'sourceCommit':subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True).strip(),'historicalIdentitySHA':hashlib.sha256(hist.read_bytes()).hexdigest(),'rows':len(rows),'classes':counts,'catalogSHA':hashlib.sha256(out.read_bytes()).hexdigest(),'scope':'source identity and authored behavior only; historical graphical visibility not reused as present combat evidence; actual runtime type and all measurements pending'}
    with out.with_suffix('.origin.json').open('x')as f:json.dump(probe,f,indent=2);print(json.dumps(probe))
if __name__=='__main__':
    a=argparse.ArgumentParser(description=__doc__);a.add_argument('--source',type=Path,required=True);a.add_argument('--out',type=Path,required=True);p=a.parse_args();main(p.source,p.out)
