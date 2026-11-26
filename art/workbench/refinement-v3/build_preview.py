from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
out=Path('art/workbench/refinement-v3');old=Image.open('art/workbench/crafting-upper-v2.png').convert('RGBA')
# Native pixel panel with four chest rows. Real slot grid remains 18px; one empty bottom row adds breathing room.
p=Image.new('RGBA',(176,90),'#30261f');d=ImageDraw.Draw(p)
d.rectangle((1,1,174,88),fill='#806549');d.rectangle((2,2,173,87),fill='#4d3d2e');d.rectangle((4,4,171,85),fill='#594734')
# Restrained wood grain, low contrast, clear content surface.
for y in [24,49,78]:
 d.line((6,y,169,y),fill='#554330')
for x,y,w in [(10,30,13),(143,22,12),(111,67,18),(17,74,12),(151,53,13)]:d.line((x,y,x+w,y),fill='#604c37')
d.rectangle((6,4,169,14),fill='#443629');d.line((7,15,168,15),fill='#786044')
# Subtle outer joints, no gold studs or multiple borders.
d.point((3,3),fill='#ae9066');d.point((172,3),fill='#ae9066')
def slot(x,y):
 d.rectangle((x-1,y-1,x+16,y+16),fill='#302921')
 d.rectangle((x,y,x+15,y+15),fill='#645848')
 d.line((x,y,x+15,y),fill='#40362b');d.line((x,y,x,y+15),fill='#40362b')
 d.line((x,y+15,x+15,y+15),fill='#8b7860');d.line((x+15,y,x+15,y+15),fill='#8b7860')
# Standard chest-slot coordinates; no unsupported spacing between individual slots.
for row in range(3):
 for col in range(3):slot(44+col*18,18+row*18)
slot(134,36)
# Slim arrow at center of output and input rows.
d.rectangle((112,43,121,44),fill='#bd9f71');d.polygon([(121,40),(126,44),(121,47)],fill='#bd9f71')
# Recipe-book tab aligns with actual slot0 on middle row; transparent-like quiet backing.
d.rectangle((7,33,26,54),fill='#465044');d.line((7,33,26,33),fill='#778569');d.polygon([(7,54),(26,54),(26,60),(17,56),(7,60)],fill='#465044')
p.save(out/'crafting-upper-v3.png')
# Use previously drawn preview book (not a generated sprite) only as illustrative overlay.
book=Image.open('art/workbench/crafting-gui-v2.png').convert('RGB').crop((40,144,100,204)).resize((15,15),Image.Resampling.NEAREST)
# Extract just green book silhouette, discard old panel pixels.
mask=Image.new('L',book.size,0)
for y in range(book.height):
 for x in range(book.width):
  rr,gg,bb=book.getpixel((x,y))
  if gg>rr*1.12 and gg>bb*1.06:mask.putpixel((x,y),255)
p.paste(book,(9,37),mask)
ref=Image.open('art/workbench/vanilla-workbench-reference.png').convert('RGB');inv=ref.crop((928,728,1632,1104))
ui=Image.new('RGB',(704,736));ui.paste(p.resize((704,360),Image.Resampling.NEAREST).convert('RGB'),(0,0));ui.paste(inv,(0,360))
f=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',25);ud=ImageDraw.Draw(ui);ud.text((28,14),'工作台',font=f,fill='#e3d5b6')
assert ui.crop((0,360,704,736)).tobytes()==inv.tobytes();ui.save(out/'workbench-ui-v3.png')
canvas=Image.new('RGB',(1000,930),'#1c2220');cd=ImageDraw.Draw(canvas);title=ImageFont.truetype('C:/Windows/Fonts/msyhbd.ttc',28);small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',18)
cd.text((148,27),'工作台 · 简洁木质版',font=title,fill='#e3d5b6');cd.text((148,72),'轻木纹  /  统一槽位  /  图鉴书签',font=small,fill='#a6b6a8');canvas.paste(ui,(148,113));cd.text((148,878),'布局预览，非游戏截图 · 背包原样保留',font=small,fill='#99a79e');canvas.save(out/'preview.png')
print('Preview saved;176x90 RGBA native artwork;unchanged inventory crop verified;runtime untouched.')
