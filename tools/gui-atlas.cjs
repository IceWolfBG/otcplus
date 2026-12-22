// Shared deterministic pixel primitives for 512 x 256 GUI textures.
module.exports = function atlas() {
const fs=require('node:fs'),zlib=require('node:zlib');
const W=512,H=256, data=Buffer.alloc(W*H*4);
let seed=2468;
const random=n=>((seed=(Math.imul(seed,1664525)+1013904223)>>>0)>>>8)%n;
function px(x,y,c,d=0){
 const off=4*(x+y*W);
 for(let k=0;k<3;k++)data[off+k]=Math.max(0,Math.min(255,((c>>(16-8*k))&255)+d));
 data[off+3]=255;
}
function plate(x,y,w,h,c,cut=0,grain=0){
 for(let j=0;j<h;j++){
  const inset=Math.max(0,cut-Math.min(j,h-1-j));
  let streak=0;
  for(let i=inset;i<w-inset;i++){
   if(grain===2 && random(8)===0)streak=random(22)-11;
   const brightness=grain?(random(9)-4+streak):0;
   px(x+i,y+j,c,brightness);
  }
 }
}
function stud(x,y){
 plate(x-2,y-2,5,5,0x49210e,1);
 plate(x-2,y-2,4,4,0xc57e22,1);
 plate(x-1,y-2,2,3,0xffd569);
 plate(x-1,y-2,2,1,0xfff2b8);
}
const r=plate;
// Two states. The last five columns are the fixed right end of a short key.
function button(x,y,w,h,hover,coin){
 const edge=hover?0x6d380e:0x51301e;
 r(x,y,w,h,0x452517,4);
 r(x,y+1,w,h-2,hover?0xb66b1b:0x84502d,4,1);
 r(x,y,w,h-3,edge,4);
 r(x+1,y+1,w-2,h-5,hover?0xf4a629:0xc49863,4);
 r(x+1,y+1,w-2,h-7,hover?0xffd35f:0xf8daa0,4);
 r(x+2,y+2,w-4,h-8,hover?0xf5c554:0xad7847,3);
 r(x+2,y+2,w-5,h-9,0xfff4cb,3);
 r(x+3,y+3,w-6,h-10,hover?0xffe793:coin?0xf8e6c9:0xe3ccb1,1,1);
 for(let j=4;j<h-8;j++)for(let i=4;i<w-4;i++){
  const d=Math.round(10-21*j/(h-7))+random(5)-2;
  px(x+i,y+j,hover?0xffdc87:coin?0xf4dfbc:0xdec1a4,d);
 }
 r(x+4,y+1,w-8,1,0xfff7d7);
 r(x+1,y+4,1,h-12,0xffebba);
 r(x+5,y+3,6,1,0xfffbe4);
 r(x+4,y+4,2,1,0xfffbe4);
 r(x+3,y+5,1,4,0xfffbe4);
 r(x+4,y+h-5,w-8,1,hover?0xf4ad33:0xbb8b5a);
 r(x+3,y+h-3,2,1,0xa16835);
 if(coin){
  // A shallow socket and a soft contact shadow behind the struck coin.
  r(x+16,y+21,12,2,hover?0xe4a93c:0xd7b488,1);
  r(x+18,y+22,8,1,hover?0xd39837:0xc39d70);
 }
}
function save(name) {
function be(n){let b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(name,b){let raw=Buffer.concat([Buffer.from(name),b]);return Buffer.concat([be(b.length),raw,be(zlib.crc32(raw))])}
const rows=[];
for(let y=0;y<H;y++)rows.push(Buffer.of(0),data.subarray(y*W*4,(y+1)*W*4));
const png=Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([be(W),be(H),Buffer.of(8,6,0,0,0)])),chunk('IDAT',zlib.deflateSync(Buffer.concat(rows))),chunk('IEND',Buffer.alloc(0))]);
for(const mod of ['forge-1.20.1','neoforge-1.21.1']){
 const dir=mod+'/src/main/resources/assets/otcplus/textures/gui';
 fs.mkdirSync(dir,{recursive:true});fs.writeFileSync(dir+'/'+name+'.png',png);
}
}
return {px, plate, stud, button, save};
};
