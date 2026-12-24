import sys
from gallery import actual,ui,T,hp,pos,mode
kind=sys.argv[1]
weapon={'ordinary':'minecraft:wooden_sword','axe':'minecraft:wooden_axe','fire':'minecraft:wooden_sword{Enchantments:[{id:"minecraft:fire_aspect",lvl:1s}]}'}[kind]
mode('creative');before=hp(T);actual('/item replace entity @s weapon.mainhand with '+weapon,'Replaced')
mode('survival')
# Actual teleport of the observer to 1.5m from moving target, then normal click. Never writes target stats/state.
ui('focus','video-start native-quick-'+kind+' 8','key t','wait .2','text /execute at '+T+' run tp @s ~ ~ ~1.55 180 12','wait .3','key Return','wait .15','button-down 1','wait .1','button-up 1','wait .3','shot native-quick-'+kind+'-hit','wait .65','button-down 3','wait .6','button-up 3','key t','wait .2','text /gamemode creative','wait .3','key Return','wait 3','video-status')
after=hp(T);pos(T);print('QUICK_REAL',kind,before,after,flush=True)
