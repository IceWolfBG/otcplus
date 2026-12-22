// Original till UI atlas. Run with Node 22.15+ from the repository root.
const {px,plate,stud,button,save}=require('./gui-atlas.cjs')();
function frame(o){
 const r=(x,...p)=>plate(o+x,...p);
 r(0,0,256,202,0x1e0d08,4);
 r(1,1,254,200,0x7a4228,3,2);
 r(2,1,252,1,0xc27a42);r(2,7,252,1,0x3a1a0e);
 r(4,8,248,22,0x35160f,1);
 r(6,9,244,20,0x5b2e1e,0,2);
 r(6,27,244,1,0x85462b,0,2);
 r(4,29,248,167,0x3d1b12);r(6,30,244,165,0xb78a62,0,1);
 r(7,31,242,163,0xe0bf97,0,1);r(9,32,238,161,0xefd2a9,0,1);
 r(10,33,236,159,0xf4dbb6,0,1);
 r(2,9,1,184,0x995532,0,2);r(253,9,1,184,0x532a1b);
 r(6,196,244,1,0xac6435,0,2);
 for(let x of [0,246])for(let y of [0,192]){
  r(x,y,10,10,0x3a190a,2);r(x+1,y+1,8,8,0xac641c,1,1);
  r(x+1,y+2,1,6,0xffcf62);r(x+2,y+1,6,1,0xffe08a);
  r(x+2,y+2,6,1,0xe8a337);stud(o+x+5,y+5);
 }
 // Small brass till and paper roll
 r(24,7,10,6,0x301608,1);r(25,8,8,4,0xffe4bc);r(26,9,5,1,0xc59e76);
 r(20,11,15,11,0x2a1007,1);r(21,12,13,8,0xb66b14,1);r(21,12,12,1,0xffdd6c);
 r(22,14,9,2,0x4d260e);r(18,16,14,6,0x794009,1);
 for(let j=0;j<2;j++)for(let i=0;i<4;i++)r(19-j+3*i,17+2*j,2,1,0xffda71);
 r(14,21,23,5,0x270d06,1);r(15,22,21,3,0xa65b15);r(15,22,17,1,0xffd46c);
 r(21,23,6,1,0xffeb98);r(43,12,1,12,0xc38946);
}
frame(0);frame(256);
const r=plate;
// Bevelled black glass and brass trim.
r(12,34,232,43,0x60331d,5);r(12,34,232,41,0xa56218,5,1);
r(13,35,230,39,0xf9c456,4,1);r(16,35,224,1,0xffe99b);
r(14,36,228,37,0xc38124,4,1);r(16,37,224,35,0x381d10,5);
r(17,38,222,33,0x241f1f,5,1);r(164,42,1,25,0xb58b5a);
for(let x of [18,237])for(let y of [39,70])stud(x,y);
// Receipt with notches and a narrow divider.
r(11,80,234,19,0xbb936a,3);r(11,80,234,18,0x946948,3);
r(12,81,232,16,0xfff2d5,2);r(13,82,230,14,0xfae5c4,2,1);
for(let x of [11,243]){r(x,88,2,3,0xa57950);r(x+(x===11?0:1),89,1,1,0xf4dbb6)}
r(75,85,1,9,0xbc926d);
for(let x of [17,191])r(x,107,48,1,0xb98b60);
for(let i=0;i<2;i++){
 button(44*i,204,44,44,i,true);button(90,204+i*24,112,22,i,false);
}
const marks=[
 ['.......','..###..','.#...#.','.#...#.','.#...#.','..###..','.......'],
 ['...#...','..###..','.##.##.','##...##','.##.##.','..###..','...#...'],
 ['...#...','...#...','..###..','#######','..###..','...#...','...#...'],
 ['...#...','.#.#.#.','..###..','#######','..###..','.#.#.#.','...#...'],
 ['.......','#..#..#','##.#.##','.#####.','.#####.','.......','.#####.']
];
// Outline, shadow, field, rim, highlight and glint for each metal.
const palettes=[
 [0x47201c,0x833615,0xb4552f,0xd97942,0xffb679,0xffebc2],
 [0x292637,0x514f6b,0x858398,0xa6abbd,0xe1e6f2,0xfffdf5],
 [0x672607,0xa94b03,0xde7f06,0xfab723,0xffe65b,0xfffbd0],
 [0x102b3e,0x135168,0x108699,0x22c8ce,0x85f9ed,0xeaffff],
 [0x42142a,0x4a155c,0x76279b,0xb75eda,0xe9a0ff,0xffeaff]
];
palettes.forEach((p,i)=>{
 const x=215+i*24,y=215,rad=[7,7,8,8,8][i],rim=i===4?palettes[2]:p;
 // Quantised rings keep the silhouette unbroken across diagonal steps.
 for(let b=-rad;b<=rad+1;b++)for(let a=-rad;a<=rad;a++){
  let d=Math.round(Math.hypot(a,b)),t=a+b;
  if(Math.round(Math.hypot(a,b-1))<=rad)px(x+a,y+b,p[0]);
  if(d>rad)continue;
  let c;
  if(d===rad)c=p[0];
  else if(d>=rad-1){
   const flare=(t>=-8&&t<=-6)||(t>=4&&t<=5);
   c=rim[flare?5:t<-4?4:t<3?3:t<7?2:1];
   if(b>=rad-1)c=rim[2];
  }else if(d===rad-2)c=p[t<0?1:4];
  else c=p[t<-5?3:t>5?1:2];
  px(x+a,y+b,c);
 }
 for(const shadow of [1,0])marks[i].forEach((line,b)=>[...line].forEach((v,a)=>{
  if(v==='#')px(x+a-3,y+b-3+shadow,shadow?p[1]:rim[(b<=1||a+b===5)?5:4]);
 }));
 const sx=x-Math.floor(rad*.55), sy=y-Math.floor(rad*.55);
 r(sx-1,sy,3,1,rim[5]);r(sx,sy-1,1,3,rim[5]);
});
save('till');
