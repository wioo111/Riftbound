from pathlib import Path
lines=[]
for row in Path('before/localcams').read_text().splitlines():
 n,*v=row.split()
 if n not in ('town','aerial','east','mine_overview'):v[-1]='.98'
 if n=='hall':v[3:7]=['110.5','10','15.0','101']
 if n=='chapel':v[:6]=['65.5','103.5','36.62','67','85','50']
 lines.append(' '.join([n,*v]))
lines.extend("""approach 92.5 193.5 36.62 100 159 40 92 .97
backyard 148.5 145.5 36.62 145 126 43 94 .21
window 92.5 144.5 36.62 92 125 43 79 .98
darkwindow 92.5 144.5 36.62 92 125 43 79 .98
chapel_day 67.5 85.5 43.62 66 69 48 91 .16
town_night 44 210 112 110 103 35 79 .97
arch 108.5 20.5 8.62 110 10 15.3 99 .99""".splitlines())
Path('localcams').write_text('\n'.join(lines)+'\n')
