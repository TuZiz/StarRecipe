"""Layout preview only. Original pixel art; vanilla inventory copied without editing."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import shutil

OUT = Path(__file__).resolve().parent
source = Path('C:/Users/32633/AppData/Local/Temp/codex-clipboard-06643a0a-7ff3-43e9-883d-d393a4158957.png')
reference = OUT / 'vanilla-workbench-reference.png'
if not reference.exists():
    shutil.copy2(source, reference)
original = Image.open(reference).convert('RGB')

# Three chest rows: icon grid is 18px; all buttons sit on real slot coordinates.
panel = Image.new('RGBA', (176,72), '#2B2019')
d = ImageDraw.Draw(panel)
d.rectangle((1,1,174,70), fill='#A17B4B')
d.rectangle((2,2,173,69), fill='#704D32')
d.rectangle((4,4,171,68), fill='#64472F')
for y in range(18,68,12):
    d.line((5,y,170,y), fill='#4B3526')
    d.line((5,y+1,170,y+1), fill='#765337')
    for x in range(12,148,32):
        d.line((x,y+5,x+13,y+5),fill='#6C4D33')
        d.line((x+5,y+9,x+20,y+9),fill='#5A3F2C')
d.rectangle((6,4,169,14),fill='#33291F')
d.line((7,15,168,15),fill='#B18A53')
d.line((2,70,173,70),fill='#B38C56')
for x in (3,170):
    d.rectangle((x,3,x+2,5),fill='#C39A5F')
    d.point((x+1,4),fill='#59402A')

def slot(x,y,result=False):
    d.rectangle((x-1,y-1,x+16,y+16),fill='#2B211B')
    d.rectangle((x,y,x+15,y+15),fill='#493C30')
    d.line((x,y,x+15,y),fill='#241D18')
    d.line((x,y,x,y+15),fill='#241D18')
    d.line((x-1,y+16,x+16,y+16),fill='#80B19C' if result else '#A17A48')

# left material grid / centered arrow / one output slot
d.rectangle((40,16,101,70),fill='#3D2C22')
for r in range(3):
    for c in range(3): slot(44+c*18,18+r*18)
slot(134,36,True)
d.rectangle((109,42,120,44),fill='#D8B67B')
d.polygon([(120,38),(127,43),(120,48)],fill='#D8B67B')

# Explicit recipe-book entry; no status slot / back slot / decorative 3x3 grid.
d.rectangle((6,33,27,55),fill='#362A20')
d.line((7,55,26,55),fill='#75A28E')
panel.save(OUT/'crafting-upper-v2.png')
# The book is a real GUI item; draw it only in the explanatory preview.
d.polygon([(10,38),(17,36),(24,39),(17,42)],fill='#99BE80')
d.polygon([(10,39),(17,42),(24,40),(24,47),(17,50),(10,46)],fill='#31573A')
d.line((11,42,17,45,23,42),fill='#DCF0B5',width=1)
d.line((11,44,17,47,23,44),fill='#AEC797',width=1)
d.line((17,42,17,49),fill='#5F8757')


# Exact lower portion of supplied vanilla screenshot; no recoloring or redrawing.
inventory=original.crop((928,728,1632,1104))
combined=Image.new('RGB',(704,664))
combined.paste(panel.resize((704,288),Image.Resampling.NEAREST).convert('RGB'),(0,0))
# Preview labels represent game-rendered text; do not bake them into the skin texture.
labels=ImageDraw.Draw(combined)
ui_font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',29)
labels.text((40,13),'工作台',font=ui_font,fill='#D2E5CC')
labels.text((32,228),'配方',font=ui_font,fill='#C6D8B6')
labels.text((532,77),'产物',font=ui_font,fill='#D7BC8C')
combined.paste(inventory,(0,288))
assert combined.crop((0,288,704,664)).tobytes() == inventory.tobytes()
combined.save(OUT/'crafting-gui-v2.png')

preview=Image.new('RGB',(1024,866),'#191E20')
draw=ImageDraw.Draw(preview)
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',19)
bold=ImageFont.truetype('C:/Windows/Fonts/msyhbd.ttc',27)
draw.text((160,26),'工作台 GUI · 第二版',font=bold,fill='#E2D4B7')
draw.text((160,72),'3×3材料 → 产物    ·    配方入口    ·    背包保持原版',font=font,fill='#B9CCBF')
preview.paste(combined,(160,114))
draw.text((160,802),'布局预览，非游戏截图；下方背包直接取自你提供的截图。',font=font,fill='#A3AFB0')
preview.save(OUT/'workbench-preview-v2.png')
print('Preview created; vanilla inventory pixels preserved exactly. No runtime files modified.')
