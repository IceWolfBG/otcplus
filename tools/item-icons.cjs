// Original 32px inventory sprites. Run from the project root with Node 22.15+.
const fs=require('node:fs'),zlib=require('node:zlib');
const palette={
 '#':'271821','b':'573028','w':'88402a','W':'bf6940',
 'd':'91551f','a':'ce802e','g':'f4b545','G':'ffdc72','H':'fff4b0',
 'r':'8d2130','R':'df3940','s':'ff8571',
 'k':'221d26','t':'473038','P':'fff9e7','p':'ffe6b5','o':'dfb77b','c':'af8150'
};
// A clipped paper tag with a brass eyelet, red cord and a chair stamp.
function seatTag(){
 const rows=Array.from({length:32},()=>Array(32).fill('.'));
 const line=(x,y,s)=>[...s].forEach((c,i)=>{if(c!==' ')rows[y][x+i]=c});
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
  const u=Math.round((x-14)*.866-(y-18)*.5)+13;
  const v=Math.round((x-14)*.5+(y-18)*.866)+8;
  const dist=Math.min(u-1,v,26-u,16-v,29-u-Math.abs(v-8));
  if(dist<0)continue;
  let c=dist===0?'#':dist===1?(v>8?'d':'G'):dist===2?(v>8?'o':'P'):'p';
  if(v===15&&dist===1)c='w';
  if(v===3&&dist>=3)c='H';
  if((v===6&&u>=13&&u<=17)||(v===9&&u>=13&&u<=16))c='c';
  rows[y][x]=c;
 }
 // Maintain a dark border at diagonals as well as the bottom edge.
 const mask=rows.map(r=>r.slice());
 for(let y=1;y<31;y++)for(let x=1;x<31;x++)if(mask[y][x]==='.'&&
   [mask[y-1][x],mask[y+1][x],mask[y][x-1],mask[y][x+1]].some(c=>c!=='.'&&c!=='#'))rows[y][x]='#';
 const stamp=[
 '  bbbb  ',
 ' bsRRrb ',
 ' bRgrrb ',
 ' bbbbb  ',
 ' b      ',
 ' bsRRRrb',
 ' bwwwwwb',
 ' bw  bw ',
 ' bw  bw '
 ];
 stamp.forEach((s,j)=>line(6,17+j,s));
 ['  bbb  ',' bHGgb ','bGg##ab','bga##ab',' bdggb ','  bbb  '].forEach((s,j)=>line(17,11+j,s));
 ['      ####  ','    ##sRRr# ','   #sRr##Rr#','  #sRr#  #R#','  #Rr#   #R#','  #R#   #Rr#','  #R#  #Rr# ','  #R# #Rr#  ','  #r##Rr#   ',' #r#Rrr#    ',' #Rrr##     ','#Rr##       ',' #          '].forEach((s,j)=>line(20,1+j,s));
 return rows;
}
const sprites={
 seat_marker:seatTag(),
 cash_register:[
 '.......######...',
 '......#PPPPpo#..',
 '....###Pccooc#..',
 '...#HGGggggga#..',
 '...#g#kGkGG#d#..',
 '...#a#ttktk#d##.',
 '..#HGggggggad#g#',
 '..#agbgbgbgad#d#',
 '.#GHPbPbRbPgd##.',
 '.#gGbGbGbGbga#..',
 '#HGgggggggggad#.',
 '#adWWwwwwwwWdd#.',
 '#gbwb####bbwad#.',
 '#gbwbHGGgbbwad#.',
 '#dgggaaaaaaadd#.',
 '.#############..'
 ]
};
function be(n){const b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(t,b){const d=Buffer.concat([Buffer.from(t),b]);return Buffer.concat([be(b.length),d,be(zlib.crc32(d))])}
function png(w,h,rgba){
 const rows=[];
 for(let i=0;i<h;i++)rows.push(Buffer.of(0),rgba.subarray(4*i*w,4*(i+1)*w));
 return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([be(w),be(h),Buffer.of(8,6,0,0,0)])),chunk('IDAT',zlib.deflateSync(Buffer.concat(rows))),chunk('IEND',Buffer.alloc(0))]);
}
// Sketch on a 16x16 grid, then ink the hardware and highlights at half-pixels.
function detail(grid){
 const rows=Array.from({length:32},(_,y)=>Array.from({length:32},(_,x)=>grid[y>>1][x>>1]));
 const line=(x,y,s)=>[...s].forEach((c,i)=>rows[y][x+i]=c);
  line(14,2,'PPPPPPPPPPo');line(14,3,'PoocccooPpo');line(14,4,'PpppppppPpo');
  line(14,5,'PcooccocPpo');line(8,7,'gaddddddddddddda');
  line(8,7,'Gdbbbbbbbbbbbbda');
  line(8,8,'GdkGkkGGGkGGGkda');line(8,9,'GdkGkkGkGkGkGkdg');
  line(8,10,'gdkGkkGkGkGkGkda');line(8,11,'adkGkkGGGkGGGkdd');
  line(6,12,'HHGGggggggggggggaa');line(6,13,'gaaaaadddddddddada');
  for(let j=0;j<3;j++)for(let i=0;i<5;i++){
   const x=7-j+4*i,y=14+j*2;
   const red=(i===3&&j===1)||(i===0&&j===2);
   line(x,y,red?'sRRd':j===0?'GHgb':'PPob');line(x,y+1,red?'wrrb':'ocdb');
  }
  line(2,20,'HHGGGHHggggggggGGgggggggaa');line(2,21,'gdaaaaaaaaaaaaaaaddddddddd');
  line(4,22,'dbbbbbbbbbbbbbbbbbbbd');line(5,23,'WWWWwwwwwwwwwwwwwww');
  line(6,24,'wgbb##########bbgw');line(9,25,'b#GGGGGGGG#b');
  line(9,26,'b#Hggggggg#b');line(9,27,'bbddddddddbb');
  line(4,28,'ggGGggggggggggggggggga');
  line(28,13,'Hg');line(28,14,'ga');line(27,15,'bbd');line(27,16,'bb#');
 return rows;
}
function draw(grid,k=1){
 const rows=grid===sprites.seat_marker?grid:detail(grid);
 const w=32*k,data=Buffer.alloc(4*w*w);
 if(rows.length!==32||rows.some(s=>s.length!==32))throw Error("Expected 32x32 pixels");
 for(let y=0;y<w;y++)for(let x=0;x<w;x++){
  const ch=rows[Math.floor(y/k)][Math.floor(x/k)];
  if(ch!=='.')data.set(Buffer.from(palette[ch].concat('ff'),'hex'),4*(y*w+x));
 }
 return png(w,w,data);
}
for(const [item,rows] of Object.entries(sprites)){
 for(const mod of ['forge-1.20.1','neoforge-1.21.1']){
  const dir=mod+'/src/main/resources/assets/otcplus/';
  fs.mkdirSync(dir+'textures/item',{recursive:true});
  fs.writeFileSync(dir+'textures/item/'+item+'.png',draw(rows));
  fs.writeFileSync(dir+'models/item/'+item+'.json',JSON.stringify({
   parent:'minecraft:item/generated',textures:{layer0:'otcplus:item/'+item}
  },null,2)+'\n');
 }
 if(process.argv[2])fs.writeFileSync(process.argv[2]+'/'+item+'.png',draw(rows,8));
}
