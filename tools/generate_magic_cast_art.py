"""Generate the original 3D projectile item models shown by vanilla ThrownItemRenderer."""
import json
from pathlib import Path
from PIL import Image

BASE=Path(__file__).resolve().parents[1]/'src/main/resources/assets/riftstrata'
FACES=('north','south','east','west','up','down')


def element(lo,hi, material, twist=None):
    e={'from':lo,'to':hi,'faces':{side:{'uv':[0,0,16,16],'texture':f'#{material}'} for side in FACES}}
    if twist:
        axis,angle=twist
        e['rotation']={'origin':[8,8,8],'axis':axis,'angle':angle,'rescale':False}
    return e


def skin(name, colors, salt):
    img=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16):
            band=2 if (x+y*2+salt)%9==0 else int((x+salt//3 < y+1))
            rgb=colors[band]
            k=((13*x+7*y+salt)%13)-6
            img.putpixel((x,y),tuple(max(0,min(255,v+k)) for v in rgb)+(255,))
    img.save(BASE/f'textures/item/{name}.png')


def output(name, elements, colors):
    skin(name,colors,13)
    skin(f'{name}_shine',tuple(tuple(min(255,v+42) for v in k) for k in colors),29)
    model={'ambientocclusion':False,'gui_light':'front','textures':{
        'particle':f'riftstrata:item/{name}','facet':f'riftstrata:item/{name}','shine':f'riftstrata:item/{name}_shine'},
        'elements':elements,'display':{'ground':{'rotation':[0,0,0],'translation':[0,0,0],'scale':[1,1,1]}}}
    (BASE/f'models/item/{name}.json').write_text(json.dumps(model,indent=2)+'\n')


if __name__=='__main__':
    output('amethyst_bolt',[
        element([5,4,5],[11,12,11],'facet',('y',45)),
        element([6,2,6],[10,14,10],'facet',('y',45)),
        element([7,1,7],[9,15,9],'shine',('y',45)),
        element([6.5,6.5,4.5],[9.5,9.5,11.5],'shine',('y',45)),
    ],((101,48,162),(142,76,206),(195,118,241)))
    output('starlight_bolt',[
        element([5.5,5.5,5.5],[10.5,10.5,10.5],'shine',('y',45)),
        element([6.5,1,7],[9.5,15,9],'facet'),
        element([1,6.5,7],[15,9.5,9],'facet'),
        element([7,6.5,1],[9,9.5,15],'facet'),
        element([7.5,7.5,2],[8.5,8.5,14],'shine',('y',45)),
        element([7.5,3,7.5],[8.5,13,8.5],'shine',('z',45)),
    ],((52,105,221),(78,153,238),(155,221,251)))
