/* Isolated server integration; requires target/probe and localhost test server. */
const assert=require('node:assert/strict'),{once}=require('node:events'),fs=require('node:fs');
const mf=require('D:/codex/StarDun/.tools/bots/node_modules/mineflayer'),{rcon}=require('../target/verify-flow.cjs');
const wait=ms=>new Promise(r=>setTimeout(r,ms));
const dir=process.argv[2]||'target/paper-check';
async function run(){
 const b=mf.createBot({host:'127.0.0.1',port:25679,username:'TypesTester',version:'1.21.11',auth:'offline'});
 b._client.on('add_resource_pack',d=>setTimeout(()=>{for(const result of[3,4,0])b._client.write('resource_pack_receive',{uuid:d.uuid,result});},300));
 b.on('messagestr',m=>console.log('CHAT',m));await once(b,'spawn');await rcon('op TypesTester');await rcon('effect give TypesTester minecraft:resistance 100000 255 true');
 async function chatCheck(command,prefix){const promise=new Promise((resolve,reject)=>{const h=m=>{if(m.includes(prefix)){clearTimeout(t);b.off('messagestr',h);resolve(m);}};const t=setTimeout(()=>{b.off('messagestr',h);reject(new Error('timeout '+command));},8000);b.on('messagestr',h);});b.chat(command);return promise;}
 async function change(slot){const p=once(b,'windowOpen');await b.clickWindow(slot,0,0);const[w]=await p;await wait(100);return w;}
 async function sample(name,slot){const w=b.currentWindow;const index=w.slots.findIndex((s,i)=>i>=w.inventoryStart&&s?.name===name);assert(index>=0,'sample '+name);await b.clickWindow(index,0,0);await wait(100);await change(slot);}
 const ids=()=>new Set([...fs.readFileSync(dir+'/plugins/StarRecipe/recipe-edits.yml','utf8').matchAll(/^  (gui_[a-f0-9]+):/gm)].map(m=>m[1]));
 const kinds=['shaped','shapeless','furnace','blasting','smoking','campfire','stonecutting','smithing_transform','smithing_trim'];
 const selection=[1,4,7,19,22,25,37,40,43],created={};
 for(let i=0;i<(process.env.SR_RESUME?0:kinds.length);i++){
   if(b.currentWindow)b.closeWindow(b.currentWindow);await wait(150);await rcon('clear TypesTester');
   const smith=i>=7;
   const template=i===8?'coast_armor_trim_smithing_template':'paper';
   for(const name of smith?[template,'diamond_chestplate','diamond','netherite_chestplate']:['cobblestone','emerald'])await rcon('give TypesTester minecraft:'+name+' 1');
   await wait(180);let open=once(b,'windowOpen');b.chat('/sr manage');await open;await wait(150);
   let w=await change(48);assert.equal(w.type,'minecraft:generic_9x6');
   for(const slot of selection)assert(w.slots[slot], 'all 9 type choices visible');
   w=await change(selection[i]);assert.equal(w.type,'minecraft:generic_9x6');
   if(i<2){for(const slot of[45,46,47])assert(!w.slots[slot]||w.slots[slot].name==='black_stained_glass_pane','removed editor controls');await sample('cobblestone',10);await sample('emerald',23);}
   else if(smith){await sample(template,19);await sample('diamond_chestplate',20);await sample('diamond',21);if(i===7)await sample('netherite_chestplate',24);else await change(40);}
   else{await sample('cobblestone',20);await sample('emerald',24);if(i!==6){w=await change(38);assert(w.slots[38]?.name==='clock');if(i!==5)await change(42);}}
   const before=ids();await b.clickWindow(49,0,0);await wait(500);
   const added=[...ids()].filter(id=>!before.has(id));assert.equal(added.length,1);created[kinds[i]]=added[0];
   await chatCheck('/srprobe types native '+added[0],'TYPE PASS native');
   console.log('PASS GUI create/save/native '+kinds[i]);
 }
 if(process.env.SR_RESUME)Object.assign(created,JSON.parse(fs.readFileSync(dir+'/type-test-ids.json','utf8')));
 else fs.writeFileSync(dir+'/type-test-ids.json',JSON.stringify(created,null,2));
 for(const kind of ['furnace','blasting','smoking','campfire']){
   const id=created[kind];await rcon('starrecipe lock TypesTester '+id);await wait(350);await chatCheck('/srprobe types cook '+id+' false','TYPE PASS cook');
   await rcon('starrecipe unlock TypesTester '+id);await wait(400);
   await chatCheck('/srprobe types cook '+id+' true','TYPE PASS cook');
   console.log('PASS '+kind+' cooking event locked/unlocked');
 }
 for(const kind of ['smithing_transform','smithing_trim']){
   const id=created[kind];if(b.currentWindow)b.closeWindow(b.currentWindow);await wait(100);
   await rcon('starrecipe lock TypesTester '+id);await wait(350);await rcon('clear TypesTester');
   async function fillSmith(w){await wait(180);for(const [name,slot]of[[kind==='smithing_trim'?'coast_armor_trim_smithing_template':'paper',0],['diamond_chestplate',1],['diamond',2]]){let j=w.slots.findIndex((s,i)=>i>=w.inventoryStart&&s?.name===name);assert(j>=0,name);await b.clickWindow(j,0,0);await b.clickWindow(slot,0,0);await wait(150);}}
   let p=once(b,'windowOpen');b.chat('/srprobe types smith '+id);let[w]=await p;await fillSmith(w);await wait(300);assert(!w.slots[3],'locked native smithing result absent');b.closeWindow(w);await wait(150);
   await rcon('starrecipe unlock TypesTester '+id);await wait(400);
   await rcon('clear TypesTester');p=once(b,'windowOpen');b.chat('/srprobe types smith '+id);[w]=await p;await fillSmith(w);await wait(300);
   assert(w.slots[3],kind+' result');await chatCheck('/srprobe types smithcheck '+id,'TYPE PASS smith state');
   await b.clickWindow(3,0,0);await wait(200);assert(!w.slots[0]&&!w.slots[1]&&!w.slots[2],'smith consumes 3 inputs');
   await b.clickWindow(w.inventoryStart,0,0);b.closeWindow(w);await wait(150);console.log('PASS native '+kind+' lock/take/enchants/trim');
 }
 const id=created.stonecutting;await rcon('starrecipe unlock TypesTester '+id);await wait(350);
 await rcon('clear TypesTester');const wp=once(b,'windowOpen');b.chat('/srprobe types stone '+id);const[w]=await wp;await wait(200);
 const source=w.slots.findIndex((s,i)=>i>=w.inventoryStart&&s?.name==='cobblestone');assert(source>=0);await b.clickWindow(source,0,0);await b.clickWindow(0,0,0);await wait(200);
 const message=await chatCheck('/srprobe types stoneindex '+id,'TYPE STONE INDEX');const index=+message.split(' ').at(-1);
 b._client.write('enchant_item',{windowId:w.id,enchantment:index});await wait(250);assert.equal(w.slots[1]?.name,'emerald');await b.clickWindow(1,0,0);await wait(200);assert(!w.slots[0]);await b.clickWindow(w.inventoryStart,0,0);b.closeWindow(w);await wait(200);console.log('PASS native stonecutting consumes input and yields result');
 // Real block ticking, not only synthetic event checks.
 const fp=once(b,'windowOpen');b.chat('/srprobe types realcook '+created.furnace);const[fw]=await fp;
 await wait(13000);assert.equal(fw.slots[2]?.name,'emerald','real furnace completed custom recipe');assert(!fw.slots[0]);b.closeWindow(fw);b.chat('/srprobe types cleanup '+created.furnace);await wait(150);console.log('PASS real furnace ticking consumes source and produces configured item');
 if(process.env.SR_CE){
   for(const [kind,choice]of[['furnace',7],['smithing_transform',40]]){
     if(b.currentWindow)b.closeWindow(b.currentWindow);await wait(120);await rcon('clear TypesTester');b.chat('/srprobe cesamples');await wait(200);
     if(kind==='smithing_transform'){await rcon('give TypesTester diamond_chestplate');await rcon('give TypesTester diamond');await wait(160);}
     let p=once(b,'windowOpen');b.chat('/sr manage');await p;await wait(120);await change(48);await change(choice);
     if(kind==='furnace'){await sample('paper',20);await sample('emerald',24);}else{await sample('paper',19);await sample('diamond_chestplate',20);await sample('diamond',21);await sample('emerald',24);}
     const before=ids();await b.clickWindow(49,0,0);await wait(450);const[id]=[...ids()].filter(id=>!before.has(id));assert(id);created['ce_'+kind]=id;
     await rcon('starrecipe unlock TypesTester '+id);await wait(350);
     if(kind==='furnace'){await chatCheck('/srprobe types cook '+id+' true','TYPE PASS cook');await chatCheck('/srprobe types wrongcook '+id,'TYPE PASS wrong CE');}
     else{await rcon('clear TypesTester');p=once(b,'windowOpen');b.chat('/srprobe types smith '+id);const[sw]=await p;await wait(200);for(const[name,slot]of[['paper',0],['diamond_chestplate',1],['diamond',2]]){const j=sw.slots.findIndex((s,i)=>i>=sw.inventoryStart&&s?.name===name);assert(j>=0);await b.clickWindow(j,0,0);await b.clickWindow(slot,0,0);await wait(150);}assert.equal(sw.slots[3]?.name,'emerald');await chatCheck('/srprobe types smithcheck '+id,'TYPE PASS smith state');await b.clickWindow(3,0,0);await wait(200);assert(!sw.slots[0]&&!sw.slots[1]&&!sw.slots[2]);await b.clickWindow(sw.inventoryStart,0,0);b.closeWindow(sw);}
     console.log('PASS CE '+kind+' identity/material guard/output');
   }
   fs.writeFileSync(dir+'/type-test-ids.json',JSON.stringify(created,null,2));
 }
 await chatCheck('/srprobe types images','TYPE PASS images');
 let op=once(b,'windowOpen');b.chat('/sr manage');await op;await wait(150);const d=await change(10);assert(d.slots[4],'delete target moved up');assert(!d.slots[13]||d.slots[13].name==='black_stained_glass_pane');await chatCheck('/srprobe scan','PROBE NONITALIC');
 b.closeWindow(d);b.quit();console.log('ALL TYPE FLOWS PASSED');
}
run().then(()=>setTimeout(()=>process.exit(0),200)).catch(e=>{console.error(e);process.exit(1)});setTimeout(()=>process.exit(1),180000).unref();
