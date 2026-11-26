"""Deterministic revision of existing native pixel source; no generative image API."""
from pathlib import Path
import json,runpy,yaml,re
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parents[2]
scope={'__file__':str(ROOT/'art/gui-suite-v2/build_preview.py')}
source=ROOT/'art/gui-suite-v2/build_preview.py'
exec(compile(source.read_text(encoding='utf-8').split('for page,(title,subtitle) in PAGES.items():')[0],str(source),'exec'),scope)
class Quoted(yaml.SafeDumper):
 def increase_indent(self,flow=False,indentless=False):return super().increase_indent(flow,False)
 def represent_mapping(self,tag,mapping,flow_style=None):
  node=super().represent_mapping(tag,mapping,flow_style)
  for key,_ in node.value:
   if len(key.value)>1 and re.fullmatch(r'[a-zA-Z_][a-zA-Z0-9_.-]*',key.value):key.style=None
  return node
Quoted.add_representer(str,lambda d,s:d.represent_scalar('tag:yaml.org,2002:str',s,style="'"))
def save(path,data):path.write_text(yaml.dump(data,Dumper=Quoted,allow_unicode=True,sort_keys=False,default_flow_style=False,width=200),encoding='utf-8')
res=ROOT/'src/main/resources/gui';pack=ROOT/'craftengine/starrecipe-suite';tex=pack/'resourcepack/assets/starrecipe/textures/gui/suite'
out=ROOT/'art/gui-suite-v3/book-cards-v2';out.mkdir(exist_ok=True)
preview=[]
for path in [res/'main.yml',res/'detail.yml',*sorted(res.glob('detail-*.yml'))]:
 cfg=yaml.safe_load(path.read_text(encoding='utf-8'));id=path.stem.replace('-','_')
 old=tex/(id+'.png');hist=out/(id+'-before.png')
 if old.exists() and not hist.exists():hist.write_bytes(old.read_bytes())
 cfg['pixel-layout-version']=1
 if id!='main':
  cfg['title']='<#83DDCD>配方详情 <#9CAEA2>· <type> <#9CAEA2>· <state>'
  if id=='detail':
   cfg['shape']=['#########','#abc#o###','#def#FFF#','#ghi#FFF#','####B####']
   cfg['items'].pop('s',None)
   cfg['fill-item-model']='starrecipe:gui_hitbox'
  else:
   cfg['shape']=[row.replace('U','#') for row in cfg['shape']];cfg['items'].pop('U',None)
  cfg['skin-id']='starrecipe:suite_'+id+'_v2'
 cfg['skin-shape']=cfg['shape'].copy()
 save(path,cfg)
 im=scope['base'](len(cfg['shape']));d=ImageDraw.Draw(im)
 for row,line in enumerate(cfg['shape']):
  for col,ch in enumerate(line):
   action=cfg['items'].get(ch,{}).get('action','decoration')
   if action in ('decoration','fill'):continue
   scope['well'](d,8+col*18,18+row*18,'#80B19C' if action=='result' else '#A17A48')
 if id=='detail':
  # Six true hitbox slots x=98..151,y=54..87. Whole rectangle is a single card.
  d.rectangle((97,53,152,88),fill='#2B211B');d.rectangle((98,54,151,87),fill='#34584D')
  d.line((99,55,150,55),fill='#83B59B');d.line((99,86,150,86),fill='#223D34')
  d.rectangle((104,62,113,64),fill='#A9D8AD');d.polygon([(113,59),(118,63),(113,67)],fill='#A9D8AD')
  f=ImageFont.truetype('C:/Windows/Fonts/simsun.ttc',12)
  # Rasterize text at native size with a binary mask, no antialiased blur.
  mask=Image.new('1',(48,14));ImageDraw.Draw(mask).text((0,-1),'填入合成',font=f,fill=1)
  im.paste('#E3D6AC',(101,72),mask)
  ax,ay=85,44
 elif id.startswith('detail_'):ax,ay=(94 if 'smithing' in id else 80),62
 else:ax=ay=None
 if ax is not None:
  d.rectangle((ax,ay-1,ax+9,ay+1),fill='#D8B67B');d.polygon([(ax+9,ay-5),(ax+15,ay),(ax+9,ay+5)],fill='#D8B67B')
 im.save(old)
 # Show exactly the pixel panel, runtime title/items are composited only in this preview.
 view=im.copy();vd=ImageDraw.Draw(view);f=ImageFont.truetype('C:/Windows/Fonts/simsun.ttc',10)
 vd.text((9,4),'配方图鉴' if id=='main' else '配方详情 · 无序配方 · 已解锁',font=f,fill='#9CD6C4')
 if id=='detail':
  for x in (26,44,62):scope['icon'](vd,x,36,'book')
  scope['icon'](vd,98,36,'book')
 preview.append((id,view))
images=yaml.safe_load((pack/'configuration/images.yml').read_text(encoding='utf-8'))
for old in list(images['images']):
 if old.startswith('starrecipe:suite_detail') and not old.endswith('_v2'):images['images'][old+'_v2']=images['images'].pop(old)
save(pack/'configuration/images.yml',images)
assets=pack/'resourcepack/assets/starrecipe'
(assets/'items').mkdir(exist_ok=True);(assets/'models/item').mkdir(parents=True,exist_ok=True)
(assets/'items/gui_hitbox.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':'starrecipe:item/gui_hitbox'}}),encoding='utf-8')
(assets/'models/item/gui_hitbox.json').write_text(json.dumps({'textures':{'particle':'minecraft:item/paper'},'elements':[]}),encoding='utf-8')
sheet=Image.new('RGB',(176*4*2,126*4+34),'#191F21');sd=ImageDraw.Draw(sheet)
for i,(id,im) in enumerate(preview[:2]):
 sheet.paste(im.resize((704,im.height*4),Image.Resampling.NEAREST),(i*704,30));sd.text((i*704+12,8),id,fill='#DAC9A8')
sheet.save(out/'preview.png')
print(out/'preview.png')
