package privateqa.crafts280;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("crafts280finalprivate")
public final class FinalRecipes {
 private static final String EXPECTED="""
1 riftstrata:frost_sigil minecraft:crafting_shaped riftstrata:frost_sigil 1
2 riftstrata:slime_crown minecraft:crafting_shaped riftstrata:slime_crown 1
3 riftstrata:suspicious_lens minecraft:crafting_shaped riftstrata:suspicious_lens 1
4 riftstrata:sky_lure minecraft:crafting_shaped riftstrata:sky_lure 1
5 riftstrata:hostile_flare minecraft:crafting_shaped riftstrata:hostile_flare 1
6 riftstrata:worm_food minecraft:crafting_shaped riftstrata:worm_food 1
7 riftstrata:bloody_spine minecraft:crafting_shaped riftstrata:bloody_spine 1
8 riftstrata:mechanical_worm minecraft:crafting_shaped riftstrata:mechanical_worm 1
9 riftstrata:abyssal_conch minecraft:crafting_shaped riftstrata:abyssal_conch 1
10 riftstrata:celestial_sigil minecraft:crafting_shaped riftstrata:celestial_sigil 1
11 riftstrata:rimeblade minecraft:crafting_shaped riftstrata:rimeblade 1
12 riftstrata:eyebrella minecraft:crafting_shaped riftstrata:eyebrella 1
13 riftstrata:scale_diamond minecraft:crafting_shaped minecraft:diamond 1
14 riftstrata:misdirection_focus minecraft:crafting_shaped riftstrata:misdirection_focus 1
15 riftstrata:lunar_ward minecraft:crafting_shaped riftstrata:lunar_ward 1
16 riftstrata:prism_lance minecraft:crafting_shaped riftstrata:prism_lance 1
17 riftstrata:abyssal_focus minecraft:crafting_shaped riftstrata:abyssal_focus 1
18 riftstrata:mana_crystal minecraft:crafting_shapeless riftstrata:mana_crystal 1
19 riftstrata:amethyst_staff minecraft:crafting_shaped riftstrata:amethyst_staff 1
20 riftstrata:starlight_staff minecraft:crafting_shapeless riftstrata:starlight_staff 1
21 riftstrata:rift_wing minecraft:crafting_shapeless riftstrata:rift_wing 1
22 riftstrata:iris_focus minecraft:crafting_shapeless riftstrata:iris_focus 1
23 riftstrata:silverlight_arrow minecraft:crafting_shapeless riftstrata:silverlight_arrow 1
24 riftstrata:armor_piercing_arrow minecraft:crafting_shapeless riftstrata:armor_piercing_arrow 1
25 riftstrata:ringing_arrow minecraft:crafting_shapeless riftstrata:ringing_arrow 1
26 riftstrata:holy_salt_bottle minecraft:crafting_shapeless riftstrata:holy_salt_bottle 1
27 riftstrata:corrosion_bottle minecraft:crafting_shapeless riftstrata:corrosion_bottle 1
28 riftstrata:crafts/food/star_apple minecraft:crafting_shapeless riftstrata:star_apple 2
29 riftstrata:crafts/food/gel_pudding minecraft:crafting_shapeless riftstrata:gel_pudding 2
30 riftstrata:crafts/food/hunter_stew minecraft:crafting_shapeless riftstrata:hunter_stew 1
31 riftstrata:crafts/food/abyss_fish_soup minecraft:crafting_shapeless riftstrata:abyss_fish_soup 1
32 riftstrata:crafts/food/crab_chowder minecraft:crafting_shapeless riftstrata:crab_chowder 1
33 riftstrata:crafts/food/honey_venison minecraft:crafting_shapeless riftstrata:honey_venison 2
34 riftstrata:crafts/food/glowberry_jam minecraft:crafting_shapeless riftstrata:glowberry_jam 2
35 riftstrata:crafts/food/eel_sushi minecraft:crafting_shapeless riftstrata:eel_sushi 4
36 riftstrata:blood_moon_sensor minecraft:crafting_shapeless riftstrata:blood_moon_sensor 1
37 riftstrata:anomaly_detector minecraft:crafting_shapeless riftstrata:anomaly_detector 1
38 riftstrata:starlight_lamp minecraft:crafting_shapeless riftstrata:starlight_lamp 2
39 riftstrata:spirit_bell minecraft:crafting_shapeless riftstrata:spirit_bell 1
40 riftstrata:rift_sensor minecraft:crafting_shapeless riftstrata:rift_sensor 1
41 riftstrata:miner_beacon_lamp minecraft:crafting_shapeless riftstrata:miner_beacon_lamp 4
42 riftstrata:crafts/stonework/042_frost_rock minecraft:crafting_shapeless riftstrata:frost_rock 8
43 riftstrata:crafts/stonework/043_corruption_rock minecraft:crafting_shapeless riftstrata:corruption_rock 8
44 riftstrata:crafts/stonework/044_crimson_rock minecraft:crafting_shapeless riftstrata:crimson_rock 8
45 riftstrata:crafts/stonework/045_abyss_rock minecraft:crafting_shapeless riftstrata:abyss_rock 8
46 riftstrata:crafts/food/smelting_cooked_venison minecraft:smelting riftstrata:cooked_venison 1
47 riftstrata:crafts/food/smelting_cooked_shark minecraft:smelting riftstrata:cooked_shark 1
48 riftstrata:crafts/food/smelting_cooked_eel minecraft:smelting riftstrata:cooked_eel 1
49 riftstrata:crafts/food/smelting_cooked_crab minecraft:smelting riftstrata:cooked_crab 1
50 riftstrata:crafts/stonework/050_polished_frost_rock minecraft:smelting riftstrata:polished_frost_rock 1
51 riftstrata:crafts/stonework/051_polished_corruption_rock minecraft:smelting riftstrata:polished_corruption_rock 1
52 riftstrata:crafts/stonework/052_polished_crimson_rock minecraft:smelting riftstrata:polished_crimson_rock 1
53 riftstrata:crafts/stonework/053_polished_abyss_rock minecraft:smelting riftstrata:polished_abyss_rock 1
54 riftstrata:crafts_1/blast_54 riftstrata:blast_stack minecraft:iron_nugget 2
55 riftstrata:crafts_1/blast_55 minecraft:blasting minecraft:copper_ingot 1
56 riftstrata:crafts_1/blast_56 minecraft:blasting minecraft:iron_nugget 1
57 riftstrata:crafts_1/blast_57 minecraft:blasting minecraft:copper_ingot 1
60 riftstrata:crafts/food/smoking_cooked_venison minecraft:smoking riftstrata:cooked_venison 1
61 riftstrata:crafts/food/smoking_cooked_shark minecraft:smoking riftstrata:cooked_shark 1
62 riftstrata:crafts/food/smoking_cooked_eel minecraft:smoking riftstrata:cooked_eel 1
63 riftstrata:crafts/food/smoking_cooked_crab minecraft:smoking riftstrata:cooked_crab 1
64 riftstrata:crafts/food/smoking_smoked_rabbit minecraft:smoking riftstrata:smoked_rabbit 1
65 riftstrata:crafts/food/smoking_smoked_cod minecraft:smoking riftstrata:smoked_cod 1
66 riftstrata:crafts/food/smoking_smoked_salmon minecraft:smoking riftstrata:smoked_salmon 1
67 riftstrata:crafts/food/smoking_dried_mutton minecraft:smoking riftstrata:dried_mutton 1
68 riftstrata:crafts/food/campfire_cooking_cooked_venison minecraft:campfire_cooking riftstrata:cooked_venison 1
69 riftstrata:crafts/food/campfire_cooking_cooked_shark minecraft:campfire_cooking riftstrata:cooked_shark 1
70 riftstrata:crafts/food/campfire_cooking_cooked_eel minecraft:campfire_cooking riftstrata:cooked_eel 1
71 riftstrata:crafts/food/campfire_cooking_cooked_crab minecraft:campfire_cooking riftstrata:cooked_crab 1
72 riftstrata:crafts/food/campfire_cooking_baked_apple minecraft:campfire_cooking riftstrata:baked_apple 1
73 riftstrata:crafts/food/campfire_cooking_baked_sweet_berries minecraft:campfire_cooking riftstrata:baked_sweet_berries 1
74 riftstrata:crafts/food/campfire_cooking_baked_glow_berries minecraft:campfire_cooking riftstrata:baked_glow_berries 1
75 riftstrata:crafts/food/campfire_cooking_baked_carrot minecraft:campfire_cooking riftstrata:baked_carrot 1
76 riftstrata:crafts/76 riftstrata:crafts_imbue minecraft:diamond_chestplate 1
77 riftstrata:crafts/77 riftstrata:crafts_imbue minecraft:diamond_pickaxe 1
78 riftstrata:crafts/78 riftstrata:crafts_imbue minecraft:bow 1
79 riftstrata:crafts/79 riftstrata:crafts_imbue minecraft:diamond_boots 1
80 riftstrata:crafts/80 riftstrata:crafts_imbue minecraft:diamond_helmet 1
81 riftstrata:crafts/81 riftstrata:crafts_imbue minecraft:diamond_leggings 1
82 riftstrata:crafts/82 riftstrata:crafts_imbue minecraft:diamond_sword 1
83 riftstrata:crafts/83 riftstrata:crafts_imbue minecraft:shield 1
84 riftstrata:crafts/84 riftstrata:crafts_imbue minecraft:crossbow 1
85 riftstrata:crafts/85 riftstrata:crafts_imbue minecraft:trident 1
86 riftstrata:crafts/86 riftstrata:crafts_imbue minecraft:diamond_chestplate 1
87 riftstrata:crafts/87 riftstrata:crafts_imbue minecraft:netherite_sword 1
88 riftstrata:crafts/stonework/088_frost_rock_bricks minecraft:stonecutting riftstrata:frost_rock_bricks 1
89 riftstrata:crafts/stonework/089_frost_rock_brick_stairs minecraft:stonecutting riftstrata:frost_rock_brick_stairs 1
90 riftstrata:crafts/stonework/090_frost_rock_brick_slab minecraft:stonecutting riftstrata:frost_rock_brick_slab 2
91 riftstrata:crafts/stonework/091_frost_rock_brick_wall minecraft:stonecutting riftstrata:frost_rock_brick_wall 1
92 riftstrata:crafts/stonework/092_chiseled_frost_rock minecraft:stonecutting riftstrata:chiseled_frost_rock 1
93 riftstrata:crafts/stonework/093_corruption_rock_bricks minecraft:stonecutting riftstrata:corruption_rock_bricks 1
94 riftstrata:crafts/stonework/094_corruption_rock_brick_stairs minecraft:stonecutting riftstrata:corruption_rock_brick_stairs 1
95 riftstrata:crafts/stonework/095_corruption_rock_brick_slab minecraft:stonecutting riftstrata:corruption_rock_brick_slab 2
96 riftstrata:crafts/stonework/096_corruption_rock_brick_wall minecraft:stonecutting riftstrata:corruption_rock_brick_wall 1
97 riftstrata:crafts/stonework/097_chiseled_corruption_rock minecraft:stonecutting riftstrata:chiseled_corruption_rock 1
98 riftstrata:crafts/stonework/098_crimson_rock_bricks minecraft:stonecutting riftstrata:crimson_rock_bricks 1
99 riftstrata:crafts/stonework/099_crimson_rock_brick_stairs minecraft:stonecutting riftstrata:crimson_rock_brick_stairs 1
100 riftstrata:crafts/stonework/100_crimson_rock_brick_slab minecraft:stonecutting riftstrata:crimson_rock_brick_slab 2
101 riftstrata:crafts/stonework/101_crimson_rock_brick_wall minecraft:stonecutting riftstrata:crimson_rock_brick_wall 1
102 riftstrata:crafts/stonework/102_chiseled_crimson_rock minecraft:stonecutting riftstrata:chiseled_crimson_rock 1
103 riftstrata:crafts/stonework/103_abyss_rock_bricks minecraft:stonecutting riftstrata:abyss_rock_bricks 1
104 riftstrata:crafts/stonework/104_abyss_rock_brick_stairs minecraft:stonecutting riftstrata:abyss_rock_brick_stairs 1
105 riftstrata:crafts/stonework/105_abyss_rock_brick_slab minecraft:stonecutting riftstrata:abyss_rock_brick_slab 2
106 riftstrata:crafts/stonework/106_abyss_rock_brick_wall minecraft:stonecutting riftstrata:abyss_rock_brick_wall 1
107 riftstrata:crafts/stonework/107_chiseled_abyss_rock minecraft:stonecutting riftstrata:chiseled_abyss_rock 1
  """;
 public FinalRecipes(){
  if(Boolean.getBoolean("riftstrata.private.crafts280"))MinecraftForge.EVENT_BUS.addListener(this::onStart);
 }
 void onStart(ServerStartedEvent event){
  var s=event.getServer();var w=s.overworld();
  if (!s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().equals("Crafts280FinalSynthetic"))
    throw new IllegalStateException("isolated test world only");
  try {
   int seen=0;
   for(String line:EXPECTED.strip().split("\\R")){
    var cols=line.strip().split(" +");
    var rx=s.getRecipeManager().byKey(new ResourceLocation(cols[1])).orElseThrow(()->new IllegalStateException(line+" not loaded"));
    var ser=BuiltInRegistries.RECIPE_SERIALIZER.getKey(rx.getSerializer()).toString();
    var stack=rx.getResultItem(w.registryAccess());
    var output=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    if (!ser.equals(cols[2]) || !output.equals(cols[3]) || stack.getCount()!=Integer.parseInt(cols[4]))
     throw new IllegalStateException(line+" actual serializer="+ser+" output="+output+" count="+stack.getCount());
    System.out.println("PRIVATE_CRAFTS280_RECIPE "+line); seen++;
   }
   if(seen!=105)throw new IllegalStateException("wrong approved JSON set size "+seen);
   System.out.println("PRIVATE_CRAFTS280_PASS approved-loaded-recipe-metadata="+seen+" ; not station execution");
  }catch(Exception e){System.err.println("PRIVATE_CRAFTS280_HOLD "+e.getMessage());}
  System.out.println("PRIVATE_CRAFTS280_STOP_READY");
 }
}
