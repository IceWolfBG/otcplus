// Run with Node 22.15+ from the repository root. All labels are drawn by the client.
const {plate:r,save}=require('./gui-atlas.cjs')();
// A stitched leather wrap around two separate stacks of paper.
r(0,2,308,192,0x291714,6);
r(1,2,306,190,0x7a3028,5,1);
r(3,3,302,187,0xa34632,4,1);
r(4,6,300,182,0x612b22,4);
for(let x=8;x<303;x+=5) for(let y of [4,189])r(x,y,3,1,0xde9860);
for(let y=10;y<186;y+=5)for(let x of [2,305])r(x,y,1,3,0xdaa060);
for(let [x,w] of [[6,137],[145,157]]){
 r(x,8,w,180,0x3e2118,4);
 r(x,7,w,179,0xc3905f,4);
 r(x,8,w,177,0xf7dfab,4);
 r(x,9,w,175,0xb79367,3);
 r(x,7,w,175,0xfff4cf,3);
 r(x+1,8,w-2,173,0xffedc9,2,1);
 r(x+2,10,1,168,0xf0ce95);
 r(x+w-3,10,1,168,0xe7c68d);
}
// Spine and four brass binder rings
for(let i=0;i<5;i++)for(let x of [141-i,146+i])r(x,9,1,171,[0x9e6945,0xd19d65,0xe9bd83,0xf3d5a5,0xfae3bc][i],0,1);
for(let y of [27,70,114,157]){
 for(let x of [133,150]){r(x,y,5,7,0xbb9265,2);r(x+1,y+1,3,5,0x633628,1);}
 r(134,y+1,20,6,0x65391e,2);r(134,y,20,5,0x784020,2);
 r(135,y+1,18,3,0xd08a34,1);r(136,y+1,16,1,0xffe396);
 r(138,y,4,2,0xfff8c9);r(148,y+1,3,1,0xfff6c0);
}
// Ink ruling and tabs
r(14,30,115,1,0xc8a879);r(14,31,115,1,0xfff9d8);
for(let i=0;i<5;i++)for(let x=16;x<126;x+=4)r(x,75+i*23,2,1,0xe2c496);
r(14,169,115,1,0xd6b582);
for(let i=0;i<3;i++){
 const x=319+62*i;
 r(x,5,56,17,[0xc79362,0x214b43,0x955d37][i],2);
 r(x+1,6,54,15,[0xf6dfb7,0x396859,0xf1ca88][i],1,1);
 r(x+2,6,52,1,[0xffffe3,0x67937b,0xffe8ad][i]);
}
for(let i=0;i<2;i++){
 const y=27+23*i;
 r(319,y,109,21,i?0xf3dab1:0xd1a065,2);
 r(320,y+1,107,19,i?0xf9e3bd:0xf6d698,1,1);
 if(!i){r(319,y+1,3,19,0x993c2a,1); r(320,y+2,1,17,0xc25634);}
}
// Right-hand page. A cut ribbon doubles as the close button.
r(161,51,130,1,0xbd9059);r(161,52,130,1,0xfffcde);
// Detail and receipt panels are separate so all debit lines share one frame.
for (const [x,h] of [[0,32],[136,46]]) {
 r(x,198,132,h,0xd5b488,3);r(x+1,199,130,h-2,0xf4dfba,2,1);
 r(x+3,199,126,1,0xfef4d6);
}
for(let i=0;i<2;i++){
 let x=438+24*i;
 for(let j=0;j<18;j++){
  let h=24-Math.min(j,17-j)*.65|0;
  r(x+j,28,1,h,0x6f271f);
  if(j>0&&j<17)r(x+j,29,1,h-3,i?0xd96542:0xa33c31,0,1);
 }
 for(let k of [2,15])r(x+k,29,1,19,0xe28b5e);
}
for(let i=0;i<4;i++){
 let y=107+i*26;
 r(362,y,132,22,0x503223,3);
 r(363,y+1,130,20,[0x22483a,0x285844,0x793924,0x997e5f][i],2);
 r(363,y+1,130,18,[0x386853,0x4d8665,0x9c482e,0xdcc39d][i],2,1);
 r(365,y+2,126,1,[0x80a47c,0x9dc897,0xd67d48,0xf2dbb5][i]);
 for(let x of [370,485])r(x,y+9,3,3,i===3?0xb08f6a:0xe8c97d,1);
}
// Faded line illustration of a cafe under the last entry when the list is short.
const ink=0xdcb987, wash=0xf0d4a5;
function pen(x,y,w,h,c=ink){r(316+x,211+y,w,h,c);}
pen(0,38,82,1);pen(3,40,76,1,wash);
pen(14,10,54,28);pen(16,11,50,26,0xffedc9);
pen(25,0,32,9);pen(26,1,30,7,0xffedc9);
for(let x of [31,40,49]){pen(x,2,1,5);pen(x-2,4,5,1);pen(x-1,3,3,3);}
for(let i=0;i<8;i++)pen(14-i,8+i,54+2*i,1,i===0?ink:wash);
for(let i=0;i<9;i++){
 const x=9+i*7;pen(x,16,7,2);pen(x+1,18,5,1);
 if(i%2===0)for(let j=0;j<=6;j++)pen(x+Math.round((4-i)*(7-j)/5),9+j,6,1);
}
for(let x of [19,48]){
 pen(x,21,15,12);pen(x+1,22,13,10,0xffedc9);pen(x+7,21,1,11);
 pen(x,25,15,1);pen(x-1,33,17,2,wash);
}
pen(36,21,10,17);pen(37,22,8,15,0xffedc9);pen(38,23,6,7,wash);pen(43,31,1,2);
for(let x of [6,72]){
 pen(x,33,5,5);pen(x-1,32,7,1);pen(x+2,25,1,7);pen(x,26,2,3);pen(x+3,24,2,3);
}
const pal={k:0x4a2418,b:0x98502a,g:0xe99d27,y:0xffda65,w:0xfff1c7,
 d:0x78252a,r:0xba3740,h:0xf87358,c:0x9a6135,t:0xd99a60,a:0x4b7967,f:0x7bae84};
function icon(x,y,rows,s=2){
 if(s===2){
  const id=y===220?10+(x-404)/26:y===76?(x-320)/28:7+(y-102)/34;
  if(rows.length!==12||rows.some(row=>row.length!==12))throw Error('Invalid manual icon '+id);
  if(id>=10)icon(270+13*(id-10),198,rows,1);
  else icon(13*id,234,rows,1);
 }
 rows.forEach((line,j)=>[...line].forEach((key,i)=>{if(pal[key])r(x+i*s,y+j*s,s,s,pal[key]);}));
}
icon(346,154,[
 '.kkkkkk.kkkkkk.','.kwwwwkkkwwwwk.','kkwttwwkwwttwkk','kbwwwwwkwwwwwbk',
 'kbwtttwkwtttwbk','kbwwwwwkwwwwwbk','kbwttwwkwttwwbk','kbwwwwwkwwwwwbk',
 'kbwttwwkwttwwbk','kbwwwywkywwwwbk','kbyyyygkgyyyybk','kbbbbbbkbbbbbbk','.kkkkkkkkkkkkk.'
],1);
icon(320,76,[
 '..kkkkkkkk..','.kgyyyyyygk.','.kghhhhhhgk.','.kbrhrrhrbk.','.kbrdrrdrbk.',
 'kkbrrrrrrbkk','kykkhhhhkkyk','kgkrrrrrrkgk',
 'kbkddddddkbk','.kgyyyyyygk.','.kbkkkkkkbk.','.kk......kk.']);
icon(348,76,[
 '....kkkk....','..kkyyyykk..','.kyywwwwyyk.','.kywrwwrwyk.',
 'kywrhrrhrwyk','kywrrrrrrwyk','.kywrrrrwyk.','.kgywrrwygk.','..kggyyggk..','..krkkkkrk..','.khrk..krhk.','.kdk....kdk.']);
icon(376,76,[
 '...c..c.....','..w..w......','...w..w.....','............','kkkkkkkkkk..',
 'kwyyyyyywkk.','kbbbbbbbwkwk','kwffffffwkwk','.kwfaaawkkk.','.kwwwwwk....',
 '..kgggk.....','kyyyyyyyyk..']);

// Crown, service bell, banquet cloche and gold star
icon(404,76,[
 '.....kk.....','....kyyk....','kk..kwwk..kk','kykkkyykkkyk',
 'kwykywwykywk','kyyggyyggyyk','.kgyrhhrygk.','.kyygrrgyyk.',
 '.kgggyygggk.','.kbbbbbbbbk.','.kywygyywyk.','.kkkkkkkkkk.']);
icon(432,76,[
 '....kkkk....','....kyyk....','.....kk.....','...kkyykk...',
 '..kywwyygk..','.kywyyyyggk.','.kwyygyyggk.','.kyygggggbk.',
 'kgyyyyyyyygk','kkkkkkkkkkkk','krhhhhrrrrdk','kkkkkkkkkkkk']);
icon(460,76,[
 '....kkkk....','....kygk....','...kkkkkk...','..kwwwwyyk..',
 '.kwwwywyytk.','.kwwywwyytk.','kwwywwwyyytk','kyyyyyyttttk',
 'kkkkkkkkkkkk','kgyyyyyyyygk','.kkbbbbbbkk.','...kkkkkk...']);
icon(488,76,[
 '.....kk.....','....kyyk....','....kwwk....','...kywwyk...',
 'kkkyywwyykkk','kywwyygyyygk','.kgyyyggggk.','..kyygyggk..',
 '..kyyggggk..','.kyygkkgggk.','.kgkk..kkbk.','.kk......kk.']);
// Chef hat, heart and rising flame
icon(320,102,[
 '....kkkk....','...kwwwwk...','.kkwwwwwwkk.','kwwwwwwwwwyk',
 'kwwwwwwwwwyk','kywwwwwwwyyk','.kywywwywyk.','..kwywwywk..',
 '..kyyyyyyk..','..krrrrrrk..','..kddddddk..','..kkkkkkkk..']);
icon(320,136,[
 '............','..kkk..kkk..','.khhhkkhhhk.','khwwhrrrhhdk',
 'khwhrrrrrrdk','khhrrrrrrrdk','.khrrrrrrdk.','..khrrrrdk..',
 '...khrrdk...','....krdk....','.....kk.....','............']);
icon(320,170,[
 '......k.....','.....khk....','....khhk....','..k.khrhk...',
 '.khkhrgrk.k.','.khrgggrhkhk','khrggygggrrk','krggywygggrk',
 'krgywwwyggrk','.krgywwygrk.','..krrgggrk..','...kkkkkk...']);

// Welcome bow, winged shoe, heart coin and stitched leather.
icon(404,220,[
 '............','..kk....kk..','.khhkkkkhhk.','khwwhkkhwwhk',
 'khrhrggrhrhk','krrrddyddrrk','.kddkggkddk.','..kkhkkhkk..',
 '..khrkkrrk..','.khrk..krdk.','.kkk....kkk.','............']);
icon(430,220,[
 '............','kkk.........','kwwkk..kkk..','kywwwkkffk..',
 '.kkywkaafk..','..kwwkffakk.','...kkaaffffk','..kaaffffwwk',
 '.kffwwwwwwyk','kwwyyyyyyygk','kbbbbbbbbbbk','.kkkkkkkkkk.']);
icon(456,220,[
 '....kkkk....','..kkyyyykk..','.kywwyywyyk.','kywrryrryygk',
 'kyrrrhrrrygk','kyrrrhrrrygk','kygrrrrrgygk','kgygrrrgyygk',
 '.kgygrgyygk.','..kgyyyygk..','...kggggk...','....kkkk....']);
icon(482,220,[
 '.kk......kk.','kttkkkkkkttk','kbttttttttbk','.kbybybyybk.',
 '..ktbbbbtk..','..ktybbbyk..','..ktbbbbyk..','.ktbybybbbk.',
 'ktbbbbbbbbck','kcbkkkkkkbck','.kk......kk.','............']);

save('manual');
