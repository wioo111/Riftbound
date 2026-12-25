from pathlib import Path
p=Path('atmosphere.py');s=p.read_text()
a=s.index("   write('spawn/'+k")
b=s.index("   jobs[DELAY[k]]",a)
s=s[:a]+'''   launch=[]
   for index,(kind,X,Z,Y) in enumerate(spawns):
    # Recheck on the server. A sprinting player may reach the ambush during the warning.
    # Retry only once, then skip an occupied site for this run.
    here=f'{X+.5} {Y+off} {Z+.5}'
    stem=f'execute {active} in minecraft:overworld positioned {here} if entity @a[gamemode=survival,distance=..40]'
    people='entity @a[gamemode=survival,distance=..4]'
    safe=stem+' unless '+people
    for u in range(Y-1,Y+3):
     mat=lookup(X,Z,u)
     if u>=Y:assert mat in ['air','red_carpet'] or mat.startswith('rail:'),mat
     safe+=f' if block {X} {u+off} {Z} '+state(mat.split(':')[0])
    do=safe+f' run summon riftstrata:{kind} {here} {{PersistenceRequired:1b,Tags:["badlands_local","badlands_{k}"]}}'
    retry='retry/'+k+'_'+str(index)
    write(retry,[do]);stop.append(f'schedule clear {ns}:{retry}')
    launch.extend([do,stem+' if '+people+f' run schedule function {ns}:{retry} 60t replace'])
   write('spawn/'+k,launch)
''' +s[b:]
p.write_text(s)
p=Path('validate.py');s=p.read_text().replace("   cmd,entity,x,y,z,tags=row.split(' ',5)", """   if ' run summon ' not in row:continue
   assert 'unless entity @a[gamemode=survival,distance=..4]' in row and row.count(' if block ')==4
   cmd,entity,x,y,z,tags=row.split(' run ',1)[1].split(' ',5)""")
p.write_text(s)
