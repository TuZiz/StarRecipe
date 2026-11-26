"""V3 design-only type expansion, extending the existing deterministic pixel source."""
from pathlib import Path
SOURCE = Path(__file__).resolve().parents[1] / 'gui-suite-v2/build_preview.py'
# Reuse drawing definitions, without running or overwriting the V2 generator.
exec(compile(SOURCE.read_text(encoding='utf-8').split('for page,(title,subtitle) in PAGES.items():')[0], str(SOURCE), 'exec'))

TYPES = [
    ('shaped','有序配方','table','按 3×3 位置设置材料'),
    ('shapeless','无序配方','book','材料顺序不限'),
    ('furnace','熔炉','furnace','单材料烧炼 · 时间 / 经验'),
    ('blast','高炉','blast','单材料烧炼 · 时间 / 经验'),
    ('smoker','烟熏炉','smoker','单材料烹饪 · 时间 / 经验'),
    ('campfire','营火','fire','单材料烹饪 · 时间'),
    ('stonecutting','切石机','saw','单材料 → 产物与数量'),
    ('smithing','锻造升级','anvil','模板 + 基底 + 添加物'),
    ('trim','锻造纹饰','anvil','模板 + 装备 + 纹饰材料'),
]

old_icon=icon
def icon(d,x,y,kind):
    if kind in ('furnace','blast','smoker'):
        d.rectangle((x+2,y+2,x+13,y+14),fill='#83867D',outline='#282B27')
        d.rectangle((x+4,y+4,x+11,y+6),fill='#343B35')
        d.rectangle((x+4,y+9,x+11,y+12),fill='#242C27')
        d.rectangle((x+6,y+10,x+9,y+12),fill='#E4AC55')
        if kind=='blast':
            for a in (5,8,11): d.line((x+a,y+3,x+a,y+7),fill='#B6B8A6')
        if kind=='smoker':
            d.line((x+2,y+7,x+13,y+7),fill='#B58E61')
            d.line((x+2,y+13,x+13,y+13),fill='#906B45')
    elif kind=='fire':
        d.line((x+2,y+13,x+13,y+11),fill='#A0824D',width=3)
        d.line((x+3,y+11,x+12,y+14),fill='#64472F',width=2)
        d.polygon([(x+4,y+11),(x+3,y+7),(x+7,y+2),(x+8,y+6),(x+11,y+4),(x+13,y+10),(x+9,y+12)],fill='#DA8846')
        d.polygon([(x+6,y+10),(x+8,y+6),(x+10,y+11)],fill='#F1D784')
    elif kind=='saw':
        d.rectangle((x+2,y+9,x+14,y+14),fill='#92958B')
        d.ellipse((x+5,y+1,x+12,y+11),fill='#D0D0BB',outline='#555F57')
        d.line((x+8,y+3,x+8,y+8),fill='#7A8279')
    elif kind=='anvil':
        d.polygon([(x+1,y+3),(x+14,y+3),(x+12,y+7),(x+9,y+8),(x+9,y+11),(x+13,y+12),(x+13,y+14),(x+3,y+14),(x+3,y+12),(x+6,y+11),(x+6,y+7),(x+3,y+7)],fill='#87978E')
        d.line((x+2,y+3,x+13,y+3),fill='#C7D3BC')
    else: old_icon(d,x,y,kind)

records=[]
def export(id,title,texture,shown,labels):
    texture.save(OUT/f'textures/{id}.png')
    h=texture.height*4
    full=Image.new('RGB',(704,h+376))
    full.paste(shown.resize((704,h),Image.Resampling.NEAREST).convert('RGB'),(0,0))
    d=ImageDraw.Draw(full)
    d.text((33,12),title,font=font(25),fill='#D8DCC0')
    for x,y,text,color,size in labels: d.text((x,y),text,font=font(size),fill=color)
    full.paste(inventory,(0,h))
    assert full.crop((0,h,704,h+376)).tobytes()==inventory.tobytes()
    full.save(OUT/f'previews/{id}.png')
    records.append({'id':id,'title':title,'size':list(texture.size),'inventory_unchanged':True})

texture=base(6); d=ImageDraw.Draw(texture)
for i,t in enumerate(TYPES): well(d,26+(i%3)*54,18+(i//3)*36,'#80B19C')
well(d,8,108)
shown=texture.copy();d=ImageDraw.Draw(shown); labels=[]
for i,(_,title,kind,_) in enumerate(TYPES):
    x,y=26+(i%3)*54,18+(i//3)*36
    icon(d,x,y,kind)
    labels.append(((x+8)*4-len(title)*9,(y+18)*4,title,'#D8CCAC',18))
icon(d,8,108,'back')
export('type','选择配方类型',texture,shown,labels)

for id,title,kind,desc in TYPES:
    texture=base(6);d=ImageDraw.Draw(texture); cells=[];labels=[]
    def cell(c,r,k,accent='#A17A48'):
        x,y=8+c*18,18+r*18
        well(d,x,y,accent);cells.append((x,y,k))
    if id in ('shaped','shapeless'):
        for r in range(1,4):
            for c in range(1,4): cell(c,r,'wood' if r<3 else None)
        cell(5,2,'table','#80B19C')
        labels.append((480,232,'产物','#D9BE8D',21))
        arrow=(85,62)
    elif id in ('smithing','trim'):
        for c,k in zip((1,2,3),('book','anvil','gem')): cell(c,2,k)
        cell(6,2,'anvil','#80B19C')
        for c,text in zip((1,2,3),('模板','基底' if id=='smithing' else '装备','添加物' if id=='smithing' else '材料')):
            labels.append(((8+c*18)*4,179,text,'#D9BE8D',18))
        labels.append((535,180,'结果','#9AD1B8',18))
        labels.append((104,305,'继承原装备数据' if id=='smithing' else '结果随装备与纹饰变化','#BBD3BD',20))
        arrow=(94,62)
    else:
        cell(2,2,'stone' if id in ('blast','stonecutting') else 'wood')
        cell(6,2,'gem' if id=='blast' else 'stone','#80B19C')
        labels.extend([(176,179,'材料','#D9BE8D',20),(535,179,'产物','#9AD1B8',20)])
        if id!='stonecutting':
            cell(2,4,'compass')
            labels.append((250,376,'烹饪时间','#BBD3BD',20))
            if id!='campfire':
                cell(6,4,'gem')
                labels.append((546,376,'经验','#BBD3BD',20))
        else: labels.append((104,330,'产物数量使用样本堆叠数量','#BBD3BD',20))
        arrow=(80,62)
    ax,ay=arrow
    d.rectangle((ax,ay-1,ax+9,ay+1),fill='#D8B67B')
    d.polygon([(ax+9,ay-5),(ax+15,ay),(ax+9,ay+5)],fill='#D8B67B')
    cell(4,5,'save','#80B19C');cell(8,5,'back')
    labels.append((405,448,'保存配方','#9AD1B8',20))
    shown=texture.copy();d2=ImageDraw.Draw(shown)
    for x,y,k in cells:
        if k: icon(d2,x,y,k)
    if id in ('furnace','blast','smoker','campfire','stonecutting'):
        icon(d2,80,32,kind)
    export(id,'新增配方 · '+title,texture,shown,labels)

# Upper panels only in the overview; full previews keep the original inventory.
sheet=Image.new('RGB',(1568,3620),'#191E20');d=ImageDraw.Draw(sheet)
d.text((40,24),'配方类型补全 · 木质 GUI 预览 V3',font=font(34,True),fill='#E5D7BC')
d.text((40,78),'9 种类型 / 选择类型后进入对应编辑页 / 总览仅展示上半区，背包保持原版',font=font(22),fill='#B4C5B8')
for i,record in enumerate(records):
    x=32+(i%2)*776;y=135+(i//2)*680
    d.rounded_rectangle((x,y,x+752,y+654),radius=12,fill='#242B2A',outline='#4F5144',width=2)
    d.text((x+24,y+18),record['title'],font=font(27,True),fill='#E0CEAA')
    subtitle='工作台 / 烧炼 / 切石 / 锻造' if i==0 else TYPES[i-1][3]
    d.text((x+24,y+62),subtitle,font=font(20),fill='#B4C5B8')
    p=Image.open(OUT/f"previews/{record['id']}.png")
    sheet.paste(p.crop((0,0,704,504)),(x+24,y+105))
    d.text((x+24,y+620),'设计预览 · 尚未实现新增配方类型',font=font(18),fill='#97AAA0')
d.text((40,3550),'沿用 V2 精简按钮与删除确认布局 · 完整单页保留原版背包 · 未部署',font=font(22),fill='#B4C5B8')
sheet.save(OUT/'all-gui-preview.png')
(OUT/'manifest.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')
assert len(records)==10
with zipfile.ZipFile(OUT/'gui-pixel-preview-v3.zip','w',zipfile.ZIP_DEFLATED) as z:
    for folder in ('textures','previews'):
        for p in sorted((OUT/folder).glob('*.png')): z.write(p,p.relative_to(OUT))
    z.write(OUT/'all-gui-preview.png','all-gui-preview.png')
    z.write(OUT/'manifest.json','manifest.json')
print('10 previews exported: type selector + 9 recipe editors; inventory equality passed.')
