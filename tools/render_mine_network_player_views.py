#!/usr/bin/env python3
"""Six actual source eye-height perspectives of revised mine working halls.
Partial-block silhouettes approximate, not a native client view.
"""
from pathlib import Path
import argparse
from PIL import Image,ImageDraw
from render_realm_mining_network import source,BG,WHITE,MUTED,font
from render_royal_court_player_views import view as trace
def main(out):
 rows=source(0);out.mkdir(parents=True,exist_ok=True)
 cameras=[
  ('West sorting: three ore bins and grading furnace',(-34.5,10.62,-33.5),(-36.5,11.2,-44.5)),
  ('NE actual raised rail dispatch',(54.5,18.62,-45.5),(64.5,20.6,-46.5)),
  ('East mid-level rock-cut ore face',(61.5,2.62,18.5),(68.5,3.7,18.5)),
  ('Lower eastern quarry ledge',(59.5,-5.38,31.5),(66.5,-2.8,31.5)),
  ('SW actual narrow rock-cut heading',(-43.5,-9.38,45.5),(-52.5,-9.3,45.5)),
  ('SW raised mine loading bay',(-42.5,-9.38,60.5),(-43.5,-7.2,65.5))]
 sheet=Image.new('RGB',(1350,1480),BG);d=ImageDraw.Draw(sheet)
 d.text((25,15),'MINE NETWORK / SIX TRUE SOURCE WORKING ELEVATIONS',font=font(30),fill=WHITE)
 d.text((25,58),'Actual supported eye position and source blocks; partial blocks approximate; native textures/lighting pending',font=font(17),fill=MUTED)
 for i,(name,eye,target)in enumerate(cameras):
  x=25+(i%2)*665;y=105+(i//2)*440
  sheet.paste(trace(rows,eye,target,480,300).resize((640,400),Image.Resampling.NEAREST),(x,y));d.text((x,y+405),name,font=font(18),fill=WHITE);print(name,eye,flush=True)
 sheet.save(out/'mine-source-player-views.png')
if __name__=='__main__':
 a=argparse.ArgumentParser();a.add_argument('--output',type=Path,required=True);n=a.parse_args();main(n.output)
