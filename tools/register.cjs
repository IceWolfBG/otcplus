// Rebuild the two loaders' matching block, drawer, item model and pixel-art atlas.
// Run with Node 22.15+ from any directory.
const fs=require('node:fs'),path=require('node:path'),zlib=require('node:zlib');
const N=128, pixels=Buffer.alloc(N*N*4);
let seed=42;
function tint(c,d){return c.map(v=>Math.max(0,Math.min(255,v+d)))}
function rgb(s){return s.match(/../g).map(v=>parseInt(v,16))}
function dot(x,y,c){let k=4*(y*N+x);pixels.set(c,k);pixels[k+3]=255}
function rect(x,y,w,h,c){if(typeof c==='string')c=rgb(c);for(let j=0;j<h;j++)for(let i=0;i<w;i++)dot(x+i,y+j,c)}
function png(w,h,rgba){
  let be=n=>{let b=Buffer.alloc(4);b.writeUInt32BE(n);return b};
  function chunk(name,b){let data=Buffer.concat([Buffer.from(name),b]);return Buffer.concat([be(b.length),data,be(zlib.crc32(data))])}
  let rows=[];for(let y=0;y<h;y++)rows.push(Buffer.of(0),rgba.subarray(y*w*4,(y+1)*w*4));
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([be(w),be(h),Buffer.of(8,6,0,0,0)])),chunk('IDAT',zlib.deflateSync(Buffer.concat(rows))),chunk('IEND',Buffer.alloc(0))])
}
const tiles={};
let k=0;
function tile(name,color,style='enamel'){
 let x=(k%8)*16,y=Math.floor(k/8)*16;k++;
 tiles[name]=[x,y,16,16];
 for(let j=0;j<16;j++)for(let i=0;i<16;i++){
   seed=(Math.imul(seed,1664525)+1013904223)>>>0;
   let d=((seed>>>27)%9)-4;
   if(style==='wood')d+=[-5,6,0,-9,7,4,-3,-3][(j+(i>11&&j%5===1?1:0))%8];
   if(style==='brass')d+=[-14,0,8,23,30,13,2,-2,-6,-10,-12,0,15,9,-3,-9][(i+(j>>2))%16];
   if(style==='enamel')d+=j<3?7:j>12?-6:0;
   if(j===0||i===0)d+=22;
   if(j===15||i===15)d-=24;
   dot(x+i,y+j,tint(rgb(color),d));
 }
}
rect(0,0,128,128,'163933');
for(const [n,c,s] of [
 ['jade','226057'],['mint','397e6e'],['deep','113734'],['rim','184942'],
 ['gold','d39a46','brass'],['light','f1cd79','brass'],['bronze','976331','brass'],['steel','27282a'],
 ['wood','88452c','wood'],['walnut','522c22','wood'],['cherry','a55432','wood'],['ink','171923'],
 ['milk','f4deaa'],['red','b94535'],['paper','ffefc9'],['silver','adc3bc','brass'],
 ['coin','f2bb43','brass'],['felt','34231a'],['green','6eac76'],['glass','112725']
])tile(n,c,s);

tiles.display=[0,48,64,16]
rect(0,48,64,16,'191418')
for(let i=0;i<10;i++){rect(2+i*6,49,5,14,'241d1d');rect(2+i*6,49,5,2,'342927')}
function ornament(name,y,h,base){
 tiles[name]=[0,y,64,h];rect(0,y,64,h,base)
 const ink='d89941',shine='ffda7e'
 for(let x=0;x<32;x++)for(let j=0;j<h/2;j++){
  let dx=31-x,dy=h/2-1-j,r=Math.hypot(dx,dy);
  let gear=h>20&&((r>=7&&r<=9.5)||(r<=11&&r>=9&&Math.cos(Math.atan2(dy,dx)*12)>.05)||r<3);
  let scroll=(x<14&&j<8&&((j===2&&x>=3)||(x===3&&j>=2)||(x===6&&j>=4&&j<=6)||(j===6&&x>=6&&x<=10)||(x===10&&j>=2&&j<=6)))||(j===2&&x>=14&&h>20)||(x===3&&j>=8);
  if(gear||scroll||(h>20&&dy===0&&dx>10&&x>6))for(let X of [x,63-x])for(let Y of [y+j,y+h-1-j])rect(X,Y,1,1,(j+x)%4===0?shine:ink)
 }
}
ornament('flank',64,32,'68391c');ornament('front',96,16,'6a3221')
let body=[],drawer=[];
const views=['up','down','north','south','east','west'];
function box(a,b,t,f={},list=body){
 let faces={};
 for(let side of views){
   if(f[side]===false)continue;
   let [x,y,w,h]=tiles[f[side]||t];
   faces[side]={uv:[x/8,y/8,(x+w)/8,(y+h)/8],texture:'#atlas'}
 }
 list.push({from:a,to:b,faces})
}
const D=(a,b,t,f)=>box(a,b,t,f,drawer);


box([.75,0,1],[15.25,.64,15],'bronze')
box([.76,.64,1],[15.24,.87,15],'light')
box([1,.87,10.6],[15,3.88,14.8],'wood')
for(let x of [1,13.9])box([x,.87,1.2],[x+1.1,3.88,10.6],'walnut')
for(let x of [.95,14.85])box([x,.91,1.24],[x+.2,3.84,14.71],'wood',{east:'front',west:'front'})
box([.72,3.88,.95],[15.28,4.26,15.05],'light')
box([.93,4.26,1.22],[15.07,4.65,14.89],'bronze')
box([1,4.65,1.38],[15,5.06,14.7],'gold')
for(let i=0;i<4;i++){
 let y=5.061+i*.95,z=1.72+i*2.04;
 box([2.54,5,z],[13.46,y+.15,z+2.04],'bronze')
 for(let j=0;j<5;j++){
  let x=3+j*2.16
  box([x+.44,y+.15,z+.65],[x+1.03,y+1.08,z+1.25],'gold',{down:false})
  box([x,y+1.08,z+.26],[x+1.46,y+1.55,z+1.63],(j+i*2)%4===2?'red':'milk')
 }
}
for(let x of [1.17,13.41]){
 for(let i=0;i<9;i++){
  let z=1.55+i*.96,h=5.68+i*.48
  box([x,5.06,z],[x+1.42,h,z+.96],'bronze')
  box([x-.05,h,z],[x+1.47,h+.26,z+.96],'gold',{up:'light'})
 }
 box([x,5.06,10.19],[x+1.42,12.3,14.67],'gold')
}
box([2.54,5,9.88],[13.46,10.04,14.62],'gold',{south:'flank'})
box([2.46,10.04,10],[13.54,12.34,14.61],'bronze',{north:'display'})
box([2.38,9.72,9.65],[13.62,10.04,10.19],'light')
box([1.16,12.34,9.74],[14.84,12.71,14.68],'light')
box([1.57,12.71,10.12],[14.43,13.08,14.45],'gold')
box([2,13.08,10.49],[14,13.29,14.13],'gold')
for(let x of [1,14.59])box([x,5.08,9.24],[x+.41,9.3,14.52],'bronze',{west:'flank',east:'flank'})
box([.62,6.08,7.23],[1.18,7.42,8.57],'gold')
box([.36,6.45,5.28],[.62,7.06,8.16],'bronze')
box([.06,6.23,4.62],[.93,7.24,5.68],'wood')
// Sliding drawer, recessed felt compartments and coin stacks.
D([2.16,.89,1.15],[13.84,3.78,1.97],'wood',{north:'front'})
D([2.21,.94,1.04],[13.79,1.14,1.15],'gold')
D([2.21,3.46,1.04],[13.79,3.67,1.15],'light')
for(let x of [5.8,9.6])D([x,1.9,.46],[x+.6,2.69,1.15],'bronze')
D([5.79,2,.22],[10.21,2.58,.6],'light')
D([2.26,.91,1.97],[13.74,1.43,10.35],'walnut',{up:'felt'})
for(let i=0;i<5;i++){
 let x=2.26+2.81*i;D([x,1.43,1.97],[x+.24,3.16,10.35],'walnut',{up:'bronze'})
}
D([2.28,1.43,6.9],[13.72,3.16,7.13],'walnut',{up:'bronze'})
D([2.28,1.43,10.1],[13.72,3.16,10.35],'walnut')
for(let i=0;i<4;i++){
 let x=2.8+i*2.81,t=['coin','silver','cherry','coin'][i];
 for(let q=0;q<2;q++){
   let z=2.58+q*2.12,top=2.04+((q+2*i)%3)*.42;
   D([x,1.43,z],[x+1.84,top,z+1.78],t,{down:false})
   D([x+.2,top,z+.2],[x+1.64,top+.14,z+1.58],i===0?'light':t,{down:false})
 }
}
for(const d of ['forge-1.20.1','neoforge-1.21.1']){
 let base=path.resolve(__dirname,'..',d,'src/main/resources/assets/otcplus');
 function output(f,v){
  let fp=path.join(base,f);fs.mkdirSync(path.dirname(fp),{recursive:true});fs.writeFileSync(fp,v)
 }
 const particle=Buffer.concat(Array.from({length:16},(_,y)=>pixels.subarray(4*y*N+4*64,4*(y*N+80))));
 output('textures/block/till_particle.png',png(16,16,particle));
 output('textures/block/till.png',png(N,N,pixels));
 for(let [id,elements] of [['till',body],['drawer',drawer],['full',body.concat(drawer)]]){
  const model={parent:'minecraft:block/block',textures:{particle:'otcplus:block/till_particle',atlas:'otcplus:block/till'},elements};
  if(id==='full')model.display={gui:{rotation:[30,225,0],translation:[0,0,0],scale:[.65,.65,.65]}};
  output('models/block/'+id+'.json',JSON.stringify(model)+'\n')
 }
 output('blockstates/cash_register.json',JSON.stringify({variants:Object.fromEntries(['north','east','south','west'].map((d,i)=>['facing='+d,{model:'otcplus:block/till',y:i*90}]))})+'\n')
}
module.exports={body,drawer,pixels,png};
