"""Extend the existing pixel source. Preview overlays are not runtime textures."""
from pathlib import Path
import json
import zipfile
import yaml
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
ROOT = OUT.parents[1]
for folder in ('textures', 'previews'):
    (OUT / folder).mkdir(exist_ok=True)
FONT = 'C:/Windows/Fonts/msyh.ttc'
BOLD = 'C:/Windows/Fonts/msyhbd.ttc'
def font(n, bold=False):
    return ImageFont.truetype(BOLD if bold else FONT, n)

PAGES = {
    'type': ('选择配方类型', '新增配方 → 选择类型 → 编辑材料与产物'),
    'editor': ('新增配方 · 有序', '移除左下三个按钮 · 保留说明、保存与返回'),
    'delete': ('确认删除配方', '目标产物上移一格 · 删除与取消位置不变'),
}
PROPOSED_SHAPES = {
    'type': ['#########', '##L###R##', '####B####'],
    'editor': ['#########', '#123#####', '#456#O###', '#789#####', '####H####', '####S###B'],
    'delete': ['####O####', '##Y###B##', '#########'],
}
inventory = Image.open(ROOT/'art/workbench/vanilla-workbench-reference.png').convert('RGB').crop((928,728,1632,1104))
manifest = []

def base(rows):
    h = 18 + rows * 18
    im = Image.new('RGBA', (176,h), '#2B2019')
    d = ImageDraw.Draw(im)
    d.rectangle((1,1,174,h-2),fill='#A17B4B')
    d.rectangle((2,2,173,h-3),fill='#704D32')
    d.rectangle((4,4,171,h-4),fill='#64472F')
    for y in range(18,h-4,12):
        d.line((5,y,170,y),fill='#4B3526')
        d.line((5,y+1,170,y+1),fill='#765337')
        for x in range(12,148,32):
            d.line((x,y+5,x+13,y+5),fill='#6C4D33')
            if y+9<h-3: d.line((x+5,y+9,x+20,y+9),fill='#5A3F2C')
    d.rectangle((6,4,169,14),fill='#33291F')
    d.line((7,15,168,15),fill='#B18A53')
    for x in (3,170):
        for y in (3,h-6):
            d.rectangle((x,y,x+2,y+2),fill='#C39A5F')
            d.point((x+1,y+1),fill='#59402A')
    return im

def well(d,x,y,accent='#A17A48'):
    d.rectangle((x-1,y-1,x+16,y+16),fill='#2B211B')
    d.rectangle((x,y,x+15,y+15),fill='#493C30')
    d.line((x,y,x+15,y),fill='#241D18')
    d.line((x,y,x,y+15),fill='#241D18')
    d.line((x-1,y+16,x+16,y+16),fill=accent)

def icon(d,x,y,kind):
    # Small hand-drawn pixel placeholders, not captured Minecraft item renders.
    if kind in ('book','help'):
        d.polygon([(x+2,y+4),(x+7,y+2),(x+13,y+4),(x+13,y+12),(x+7,y+14),(x+2,y+12)],fill='#31573A')
        d.polygon([(x+2,y+3),(x+7,y+1),(x+13,y+3),(x+7,y+6)],fill='#B6CA8F')
        d.line((x+3,y+7,x+7,y+9,x+12,y+7),fill='#DCE5B4')
        d.line((x+7,y+6,x+7,y+13),fill='#789C60')
    elif kind in ('back','next'):
        if kind=='back':
            d.polygon([(x+2,y+8),(x+8,y+3),(x+8,y+6),(x+14,y+6),(x+14,y+10),(x+8,y+10),(x+8,y+13)],fill='#D8B67B')
        else:
            d.polygon([(x+14,y+8),(x+8,y+3),(x+8,y+6),(x+2,y+6),(x+2,y+10),(x+8,y+10),(x+8,y+13)],fill='#D8B67B')
    elif kind in ('close','delete'):
        d.line((x+4,y+4,x+12,y+12),fill='#DD8F79',width=3)
        d.line((x+12,y+4,x+4,y+12),fill='#DD8F79',width=3)
    elif kind in ('save','add'):
        d.polygon([(x+8,y+1),(x+14,y+6),(x+11,y+13),(x+5,y+14),(x+1,y+7)],fill='#58A880')
        d.line((x+4,y+8,x+7,y+11,x+12,y+5),fill='#D8F0BD',width=2)
    elif kind=='compass':
        d.ellipse((x+2,y+2,x+14,y+14),fill='#AFA792',outline='#302A24',width=2)
        d.polygon([(x+8,y+3),(x+10,y+9),(x+6,y+9)],fill='#CE7061')
        d.polygon([(x+8,y+13),(x+6,y+8),(x+10,y+8)],fill='#D8E3D8')
    elif kind=='key':
        d.rectangle((x+7,y+3,x+11,y+7),outline='#C4C3AB',width=2)
        d.line((x+8,y+7,x+4,y+13),fill='#D7B774',width=2)
        d.line((x+3,y+10,x+6,y+12),fill='#D7B774',width=2)
    elif kind=='table':
        d.rectangle((x+2,y+2,x+13,y+13),fill='#906038',outline='#30251B')
        d.rectangle((x+3,y+3,x+12,y+7),fill='#C39A64')
        for q in (6,9): d.line((x+q,y+3,x+q,y+7),fill='#68432B')
        d.line((x+3,y+5,x+12,y+5),fill='#68432B')
        d.rectangle((x+5,y+10,x+7,y+13),fill='#392A20')
    elif kind=='stick':
        d.line((x+5,y+12,x+11,y+3),fill='#3C2B1C',width=4)
        d.line((x+5,y+11,x+10,y+4),fill='#B88F51',width=2)
    else:
        colors = {'stone':('#92978F','#626961','#B6BAB0'), 'wood':('#AC8552','#735333','#D2AE71'), 'gem':('#79CAB8','#3B867B','#BFECDE')}
        top,side,light = colors.get(kind,colors['wood'])
        d.polygon([(x+2,y+4),(x+8,y+1),(x+14,y+4),(x+8,y+7)],fill=light)
        d.polygon([(x+2,y+4),(x+8,y+7),(x+8,y+14),(x+2,y+11)],fill=top)
        d.polygon([(x+8,y+7),(x+14,y+4),(x+14,y+11),(x+8,y+14)],fill=side)
        d.line((x+3,y+7,x+6,y+8),fill=side)

for page,(title,subtitle) in PAGES.items():
    shape = PROPOSED_SHAPES[page]
    assert all(len(row)==9 for row in shape)
    texture = Image.open(ROOT/'art/workbench/crafting-upper-v2.png').convert('RGBA') if page=='workbench' else base(len(shape))
    d = ImageDraw.Draw(texture)
    slots=[]
    for r,row in enumerate(shape):
        for c,ch in enumerate(row):
            if ch in '# ': continue
            x,y=8+c*18,18+r*18
            slots.append({'symbol':ch,'slot':r*9+c,'xy':[x,y]})
            if page!='workbench':
                accent = '#80B19C' if ch in 'OAFS' or (page=='detail' and ch=='o') else '#A17A48'
                if page=='delete' and ch=='Y': accent='#C47E68'
                well(d,x,y,accent)
    if page in ('editor','detail'):
        ay=62 if page=='editor' else 44
        d.rectangle((85,ay-1,94,ay+1),fill='#D8B67B')
        d.polygon([(94,ay-5),(100,ay),(94,ay+5)],fill='#D8B67B')
    texture.save(OUT/f'textures/{page}.png')
    shown=texture.copy()
    d=ImageDraw.Draw(shown)
    list_index=0
    for cell in slots:
        ch=cell['symbol']; x,y=cell['xy']; kind=None
        if page=='workbench': kind={'B':'book','O':'table'}.get(ch)
        elif ch=='r':
            if list_index < (18 if page=='main' else 11): kind=['wood','stone','table','gem','book','stick'][list_index%6]
            list_index+=1
        elif page in ('editor','detail') and ch in '123456789abcdefghi':
            index=('123456789' if page=='editor' else 'abcdefghi').index(ch)
            kind='wood' if index<6 else None
        else:
            kind={'L':'table','R':'gem','<':'back','>':'next','X':'close','A':'add','N':'book','O':'table','o':'table','F':'table','s':'book','B':'back','H':'help','T':'table','C':'compass','U':'key','S':'save','Y':'delete'}.get(ch)
        if kind: icon(d,x,y,kind)
    h=shown.height*4
    full=Image.new('RGB',(704,h+376))
    full.paste(shown.resize((704,h),Image.Resampling.NEAREST).convert('RGB'),(0,0))
    full.paste(inventory,(0,h))
    labels=ImageDraw.Draw(full)
    labels.text((33,12),title,font=font(26),fill='#D8DCC0')
    if page=='type':
        labels.text((156,75),'有序配方',font=font(22),fill='#D9BE8D')
        labels.text((444,75),'无序配方',font=font(22),fill='#9AD1B8')
    if page=='editor':
        labels.text((104,91),'材料样本',font=font(20),fill='#D9BE8D')
    if page=='editor':
        labels.text((480,232),'产物',font=font(21),fill='#D9BE8D')
        labels.text((405,376),'样本说明',font=font(20),fill='#BBD3BD')
        labels.text((405,448),'保存配方',font=font(20),fill='#9AD1B8')
    if page=='detail':
        labels.text((480,160),'产物',font=font(21),fill='#D9BE8D')
        labels.text((480,232),'填入合成',font=font(20),fill='#9AD1B8')
        labels.text((480,304),'已解锁',font=font(20),fill='#BBD3BD')
    assert full.crop((0,h,704,h+376)).tobytes()==inventory.tobytes()
    full.save(OUT/f'previews/{page}.png')
    manifest.append({'id':page,'title':title,'texture_size':list(texture.size),'mode':texture.mode,'slots':slots,'inventory_unchanged':True})

# Equal-sized cards show every full GUI with the same pixel scale.
sheet=Image.new('RGB',(2344,1260),'#191E20')
sd=ImageDraw.Draw(sheet)
sd.text((48,28),'新增配方 → 选择类型 → 编辑配方',font=font(34,True),fill='#E5D7BC')
sd.text((48,83),'V2 流程预览  /  精简编辑页按钮  /  删除目标上移一格  /  背包保持原版',font=font(22),fill='#A9BCB0')
for i,(page,(title,subtitle)) in enumerate(PAGES.items()):
    x=32+i*776; y=140
    sd.rounded_rectangle((x,y,x+752,y+1032),radius=12,fill='#242B2A',outline='#4F5144',width=2)
    sd.text((x+24,y+16),f'0{i+1}  {title}',font=font(27,True),fill='#E0CEAA')
    sd.text((x+24,y+61),subtitle,font=font(19),fill='#B4C5B8')
    full=Image.open(OUT/f'previews/{page}.png')
    sheet.paste(full,(x+24,y+105))
    sd.text((x+24,y+996),'像素布局示意 · 物品与文字由游戏绘制',font=font(18),fill='#8F9F98')
sd.text((48,1200),'预览稿 V2 · 新布局尚未接入插件 · 其他 GUI 沿用 V1',font=font(20),fill='#9DAEA5')
sheet.save(OUT/'all-gui-preview.png')
(OUT/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
with zipfile.ZipFile(OUT/'gui-pixel-preview-v2.zip','w',zipfile.ZIP_DEFLATED) as archive:
    for folder in ('textures','previews'):
        for path in sorted((OUT/folder).glob('*.png')): archive.write(path,path.relative_to(OUT))
    archive.write(OUT/'all-gui-preview.png','all-gui-preview.png')
    archive.write(OUT/'manifest.json','manifest.json')
assert not any(s['symbol'] in 'TCU' for m in manifest if m['id']=='editor' for s in m['slots'])
assert next(s['slot'] for m in manifest if m['id']=='delete' for s in m['slots'] if s['symbol']=='O')==4
print('Generated 3 revised previews. Editor T/C/U removed; delete target slot4; inventory pixels unchanged.')
