// Original shopkeeper character, SDF ray-marched. ./man out.rgba W H AA f0 f1..
#include <stdio.h>
#include <stdlib.h>
#include <math.h>
#include <string.h>
typedef struct{float x,y,z;}V;
#define IL static inline __attribute__((always_inline))
IL V v(float x,float y,float z){V r={x,y,z};return r;}
IL V add(V a,V b){return v(a.x+b.x,a.y+b.y,a.z+b.z);} IL V sub(V a,V b){return v(a.x-b.x,a.y-b.y,a.z-b.z);}
IL V mul(V a,float s){return v(a.x*s,a.y*s,a.z*s);} IL float dot(V a,V b){return a.x*b.x+a.y*b.y+a.z*b.z;}
IL float len(V a){return sqrtf(dot(a,a));} IL V nrm(V a){return mul(a,1/(len(a)+1e-9f));}
IL V cross(V a,V b){return v(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x);}
IL float cl(float x,float a,float b){return x<a?a:x>b?b:x;} IL float mx(float a,float b){return a>b?a:b;} IL float mn(float a,float b){return a<b?a:b;}
IL float smin(float a,float b,float k){float h=mx(k-fabsf(a-b),0)/k;return mn(a,b)-h*h*k*.25f;}
IL V rx(V p,float a){float c=cosf(a),s=sinf(a);return v(p.x,c*p.y-s*p.z,s*p.y+c*p.z);}
IL V ry(V p,float a){float c=cosf(a),s=sinf(a);return v(c*p.x+s*p.z,p.y,-s*p.x+c*p.z);}
IL float cap(V p,V a,V b,float r1,float r2){V pa=sub(p,a),ba=sub(b,a);float h=cl(dot(pa,ba)/dot(ba,ba),0,1);return len(sub(pa,mul(ba,h)))-(r1+(r2-r1)*h);}
IL float ell(V p,V r){V q=v(p.x/r.x,p.y/r.y,p.z/r.z);float k0=len(q);V q2=v(q.x/r.x,q.y/r.y,q.z/r.z);float k1=len(q2);return k0*(k0-1)/(k1+1e-9f);}
IL float box(V p,V b,float r){V q=v(fabsf(p.x)-b.x+r,fabsf(p.y)-b.y+r,fabsf(p.z)-b.z+r);return len(v(mx(q.x,0),mx(q.y,0),mx(q.z,0)))+mn(mx(q.x,mx(q.y,q.z)),0)-r;}
// pose: all in body space (x = his left, y up, z forward), then yaw
typedef struct{float yaw,hy,hz,lean,hyaw,hpit; float fl[4],fr[4]; float hl[3],hr[3]; float book; float blink;}P; // hands relative to shoulder
static P G; static V HIP,CH,SHL,SHR,HD,ELL,ELR,HAL,HAR,KNL,KNR,FTL,FTR,HPL,HPR; static int only_book; static V BK; static float BKr;
static V ik(V a,V t,float l1,float l2,V hint,V*end){V d=sub(t,a);float D=len(d);if(D>l1+l2-.004f){d=mul(d,(l1+l2-.004f)/D);D=l1+l2-.004f;}*end=add(a,d);V u=mul(d,1/D);
 float x=(l1*l1-l2*l2+D*D)/(2*D),h=sqrtf(mx(l1*l1-x*x,0));V n=nrm(sub(hint,mul(u,dot(hint,u))));return add(add(a,mul(u,x)),mul(n,h));}
static void setup(){HIP=v(0,G.hy,G.hz);
 #define T(p) add(HIP,rx(p,G.lean))
 CH=T(v(0,.40f,0));SHL=T(v(.205f,.455f,0));SHR=T(v(-.205f,.455f,0));HD=add(T(v(0,.60f,.015f)),v(0,.155f,.02f*sinf(G.lean)*3));
 V a;V hl=add(SHL,v(G.hl[0],G.hl[1],G.hl[2])),hr=add(SHR,v(G.hr[0],G.hr[1],G.hr[2]));
 ELL=ik(SHL,hl,.265f,.245f,v(.55f,-.35f,-1),&a);HAL=a;ELR=ik(SHR,hr,.265f,.245f,v(-.55f,-.35f,-1),&a);HAR=a;
 HPL=T(v(.1f,-.02f,0));HPR=T(v(-.1f,-.02f,0));
 FTL=v(G.fl[0],G.fl[1]+.075f,G.fl[2]);FTR=v(G.fr[0],G.fr[1]+.075f,G.fr[2]);
 KNL=ik(HPL,FTL,.385f,.375f,v(.18f,0,1),&a);FTL=a;KNR=ik(HPR,FTR,.385f,.375f,v(-.18f,0,1),&a);FTR=a;
 if(!only_book){BK=add(HAL,v(.03f,-.185f,0));BKr=1.5708f;}
}
enum{CREAM,PAJ,VEST,SKIN,HAIR,SHOE,EYE,WHT,GOLD,RED,PAGE,LIP};
static int M;
#define U(d_,m_) {float q_=d_;if(q_<d){d=q_;m=m_;}}
static float map(V p,int*mat){float d=1e9;int m=0;
 if(only_book||G.book>.5f){V q=ry(sub(p,BK),-BKr);
  /* red cloth ledger: cover boards, cream pages, gold spine and tie, name label */
  U(box(q,v(.165f,.130f,.042f),.010f),RED);U(box(sub(q,v(.014f,0,0)),v(.158f,.137f,.030f),.004f),PAGE);U(box(sub(q,v(.010f,0,0)),v(.170f,.122f,.030f),.004f),PAGE);
  U(box(sub(q,v(-.146f,0,0)),v(.024f,.131f,.046f),.012f),GOLD);U(box(sub(q,v(.112f,0,0)),v(.007f,.139f,.046f),.005f),GOLD);
  U(box(sub(q,v(-.012f,.030f,0)),v(.070f,.038f,.0445f),.003f),PAGE);
  if(only_book){*mat=m;return d;}}
 // torso
 V t=rx(sub(p,HIP),-G.lean);V tz=v(t.x,t.y,t.z*1.28f);
 float to=cap(tz,v(0,.05f,0),v(0,.37f,0),.165f,.185f)/1.28f; to=smin(to,cap(tz,v(-.13f,.42f,0),v(.13f,.42f,0),.085f,.085f)/1.28f,.09f);
 float skirt=cap(tz,v(0,.05f,0),v(0,-.17f,.0f),.166f,.205f)/1.28f; skirt=mx(skirt,-(t.y+.235f)); 
 {float b=smin(to,skirt,.05f);int mm=CREAM;
  float vest=to-.016f;vest=mx(vest,-(t.y+.03f));float gap=.028f+mx(t.y-.27f,0)*.55f;if(t.z>0)vest=mx(vest,gap-fabsf(t.x));
  U(b,mm);U(vest*.9f,VEST);
  for(int i=0;i<4;i++){U(len(sub(t,v(0,.36f-.09f*i,.146f+(i==0?-.012f:0))))-.0125f,GOLD);}
  if(t.z>0)U(box(sub(t,v(.098f,.27f,.120f)),v(.030f,.0065f,.016f),.004f),GOLD);}
 // neck, collar
 V nk=T(v(0,.47f,0));U(cap(p,nk,HD,.062f,.062f),SKIN);
 {V c=sub(rx(sub(p,HIP),-G.lean),v(0,.508f,.0f));float r=sqrtf(c.x*c.x+c.z*c.z)-.074f;float q=sqrtf(r*r+mx(fabsf(c.y)-.02f,0)*mx(fabsf(c.y)-.02f,0))-.013f;U(q,CREAM);}
 // arms
 U(smin(cap(p,SHL,ELL,.074f,.062f),cap(p,ELL,HAL,.062f,.058f),.03f),CREAM);U(smin(cap(p,SHR,ELR,.074f,.062f),cap(p,ELR,HAR,.062f,.058f),.03f),CREAM);
 {V u=nrm(sub(HAL,ELL));V c=add(HAL,mul(u,.052f));float h=len(sub(p,c))-.054f;h=smin(h,cap(p,c,add(c,add(mul(u,.05f),v(0,0,0))),.034f,.028f),.03f);h=smin(h,cap(p,c,add(c,add(mul(u,.02f),v(-.045f,.012f,.03f))),.019f,.016f),.02f);U(h,SKIN);
  u=nrm(sub(HAR,ELR));c=add(HAR,mul(u,.052f));h=len(sub(p,c))-.054f;h=smin(h,cap(p,c,add(c,mul(u,.05f)),.034f,.028f),.03f);h=smin(h,cap(p,c,add(c,add(mul(u,.02f),v(.045f,.012f,.03f))),.019f,.016f),.02f);U(h,SKIN);}
 // legs
 U(smin(cap(p,HPL,KNL,.092f,.074f),cap(p,KNL,FTL,.074f,.060f),.03f),PAJ);U(smin(cap(p,HPR,KNR,.092f,.074f),cap(p,KNR,FTR,.074f,.060f),.03f),PAJ);
 for(int i=0;i<2;i++){V f=i?FTR:FTL;float a=i?G.fr[3]:G.fl[3];V q=rx(sub(p,f),-a);q=ry(q,i?.16f:-.16f);
  float s=ell(sub(q,v(0,-.022f,.055f)),v(.062f,.052f,.125f));s=mx(s,-(q.y+.062f));U(s*.9f,SHOE);U(box(sub(q,v(0,-.064f,.05f)),v(.058f,.011f,.118f),.010f),WHT);}
 // head
 V h=sub(p,HD);if(len(h)<.45f){h=ry(h,-G.hyaw);h=rx(h,-G.hpit);
  float hd=ell(h,v(.168f,.188f,.170f));hd=smin(hd,ell(sub(h,v(0,-.085f,.03f)),v(.118f,.095f,.118f)),.07f);V hs=v(fabsf(h.x),h.y,h.z);
  hd=smin(hd,ell(sub(hs,v(.172f,-.015f,-.005f)),v(.026f,.044f,.034f)),.018f);hd=smin(hd,ell(sub(h,v(0,-.035f,.178f)),v(.027f,.030f,.030f)),.022f);U(hd,SKIN);
  float hr=ell(sub(h,v(0,.030f,-.022f)),v(.186f,.192f,.186f));float cut=h.y-(.085f+.10f*h.x*(h.x>-.05f?1:-.6f));hr=mx(hr,-mx(h.z+.02f,-cut)*1.f<0?hr:hr);
  // keep hair above the hairline in front, down to the nape behind
  float line=h.z>-.01f? .088f-cl((-h.z+.07f)*0,0,1):0;(void)line;float fr=cl((h.z+.015f)/.05f,0,1);float lim=-.10f+(.196f)*fr+.35f*h.x*fr*.25f;hr=mx(hr,(lim-h.y)*.7f);
  float q=ell(sub(h,v(.035f,.172f,.085f)),v(.118f,.050f,.085f));hr=smin(hr,q,.04f);q=ell(sub(h,v(-.085f,.155f,.085f)),v(.070f,.042f,.070f));hr=smin(hr,q,.03f);U(hr*.8f,HAIR);
  U(cap(hs,v(.008f,-.074f,.172f),v(.056f,-.079f,.153f),.0155f,.008f),HAIR);U(cap(hs,v(.056f,-.079f,.153f),v(.072f,-.068f,.143f),.008f,.004f),HAIR);           // moustache
  U(cap(hs,v(.040f,.064f,.158f),v(.092f,.060f,.139f),.0085f,.0062f),HAIR);              // brows
  U(ell(sub(hs,v(.064f,.008f,.1525f)),v(.020f,.026f*G.blink+.002f,.013f)),EYE);U(len(sub(h,v(.070f,.016f,.1645f)))-.0055f*G.blink,WHT);U(len(sub(h,v(-.058f,.016f,.1645f)))-.0055f*G.blink,WHT);
  V l=sub(h,v(0,-.126f+h.x*h.x*7.5f,.1485f-h.x*h.x*3.4f));U(len(v(mx(fabsf(l.x)-.052f,0),l.y,l.z))-.0085f,LIP);
 }
 *mat=m;return d;}
static const float COL[][3]={{.96f,.90f,.78f},{.40f,.29f,.17f},{.020f,.27f,.27f},{.60f,.30f,.17f},{.022f,.014f,.012f},{.17f,.06f,.03f},{.008f,.006f,.006f},{.95f,.95f,.92f},{1.0f,.55f,.06f},{.80f,.03f,.035f},{.98f,.93f,.80f},{.42f,.10f,.08f}};
static float S(float t){t=cl(t,0,1);return t*t*(3-2*t);}
// key poses
#define FEET {.115f,0,.02f,0},{-.115f,0,.02f,0}
static P K[]={
 /*0 walk contact, matches walk phase 0 */{1.12f,.775f,0,.06f,0,0,{.075f,0,.20f,0},{-.075f,0,-.20f,.0f},{.05f,-.47f,.03f},{-.05f,-.44f,.16f},1,1},
 /*1 feet together*/{1.05f,.76f,0,.22f,0,.15f,{.10f,0,.10f,0},{-.10f,0,-.08f,.0f},{.03f,-.46f,.12f},{-.06f,-.44f,.06f},1,1},
 /*2 crouch, book on floor*/{1.0f,.40f,-.10f,.80f,0,.25f,{.115f,0,.10f,0},{-.115f,0,-.10f,.35f},{.0f,-.36f,.22f},{-.0f,-.22f,.28f},1,1},
 /*3 let go*/{.9f,.46f,-.08f,.66f,-.2f,.0f,{.115f,0,.08f,0},{-.115f,0,-.08f,.2f},{.08f,-.36f,.12f},{-.02f,-.32f,.24f},0,1},
 /*4 up, facing us*/{.36f,.80f,0,0,.05f,-.03f,FEET,{.10f,-.46f,.08f},{-.10f,-.46f,.08f},0,1},
 /*5 crouch for jump*/{.32f,.56f,-.05f,.42f,0,-.15f,FEET,{.16f,-.36f,-.26f},{-.16f,-.36f,-.26f},0,1},
 /*6 take off*/{.28f,.86f,0,-.05f,0,-.18f,{.13f,.06f,.0f,.5f},{-.13f,.06f,.0f,.5f},{.30f,.32f,.08f},{-.30f,.32f,.08f},0,1},
 /*7 top, legs apart*/{.26f,.90f,0,.03f,0,-.08f,{.26f,.20f,.02f,.3f},{-.26f,.22f,-.02f,.3f},{.47f,.14f,.05f},{-.47f,.14f,.05f},0,1},
 /*8 landing*/{.28f,.62f,-.04f,.28f,0,-.1f,{.17f,0,.02f,0},{-.17f,0,.02f,0},{.36f,-.18f,.14f},{-.36f,-.18f,.14f},0,1},
 /*9 stand and point to the form*/{.30f,.80f,0,-.02f,.28f,0,{.135f,0,.02f,0},{-.125f,0,.0f,0},{.47f,.02f,.14f},{-.04f,-.33f,.10f},0,1},
 /*10 rest: hand on hip*/{.30f,.795f,0,-.01f,.10f,0,{.135f,0,.03f,0},{-.125f,0,.0f,0},{.40f,-.13f,.22f},{-.045f,-.345f,.075f},0,1}};
static P mix(P a,P b,float t){P r;float*x=(float*)&a,*y=(float*)&b,*z=(float*)&r;for(size_t i=0;i<sizeof(P)/4;i++)z[i]=x[i]+(y[i]-x[i])*t;r.book=a.book>.5f&&(b.book>.5f||t<.02f);return r;}
/* 0-15 walk, 16-29 put down, 30-45 jump, 46-59 point/settle, 60 book on floor, 61 blink */
static struct{float f;int k;float ease;}TL[]={{16,0,1},{19,1,1},{23,2,1},{25,3,1},{29.5f,4,1},{33,5,1},{35.5f,6,1},{39,7,1},{42.5f,8,1},{47,9,1},{53,9,1},{59,10,1}};
static void pose(float f){memset(&G,0,sizeof G);
 if(f<16){float ph=f/16;P p=K[0];float st=.20f;
  for(int s=0;s<2;s++){float u=ph+(s?.5f:0);u-=floorf(u);float*ft=s?p.fr:p.fl;if(u<.5f){ft[2]=st-4*st*u;ft[1]=0;ft[3]=u<.08f?-.25f*(1-u/.08f):(u>.38f?(u-.38f)/.12f*.35f:0);}
   else{float w=(u-.5f)*2;ft[2]=-st+2*st*S(w);ft[1]=.11f*sinf(w*3.1416f);ft[3]=.55f*(1-w)-.25f*w;}
   float sw=cosf(u*6.2832f);float*h=s?p.hr:p.hl;if(s){h[2]=.03f-.24f*sw;h[1]=-.44f+.03f*fabsf(sw);}else{h[2]=.03f-.08f*sw;}}
  p.hy=.768f+.022f*-cosf(ph*4*3.1416f);p.hyaw=-.45f;p.lean=.06f;G=p;return;}
 int n=sizeof TL/sizeof*TL;if(f>=60){G=K[10];if(f>60.5f)G.blink=.05f;return;}
 int i=0;while(i<n-2&&f>=TL[i+1].f)i++;float t=(f-TL[i].f)/(TL[i+1].f-TL[i].f);P a=K[TL[i].k],b=K[TL[i+1].k];if(i==0)a.hyaw=-.45f;G=mix(a,b,S(t));
 if(f>47&&f<53)G.hl[1]+=.05f*sinf((f-47)/6*6.2832f);
}
int main(int c,char**av){int W=atoi(av[2]),H=atoi(av[3]),AA=atoi(av[4]);FILE*o=fopen(av[1],"wb");unsigned char*img=malloc(W*H*4);
 float sc=2.06f/H;float pitch=.13f;V L=nrm(v(-.45f,.8f,.75f)),L2=nrm(v(.9f,.35f,-.55f));
 for(int a=5;a<c;a++){float f=atof(av[a]);only_book=0;pose(24.6f);G.book=1;setup();V bw=BK;float by=G.yaw;float ox=bw.x*cosf(by)+bw.z*sinf(by),oz=-bw.x*sinf(by)+bw.z*cosf(by);
  if((int)f==60){only_book=1;G.yaw=0;BK=v(ox,.128f,oz);BKr=.35f;}else{pose(f);
   /* the case turns towards us as it goes down */setup();if(G.book>.5f)BKr=1.5708f-(f>=16?S((f-16)/7)*(1.5708f-(.35f-G.yaw)):0);if(BK.y<.128f)BK.y=.128f;}
  float cy=cosf(G.yaw),sy=sinf(G.yaw);
  #pragma omp parallel for schedule(dynamic,4)
  for(int y=0;y<H;y++)for(int x=0;x<W;x++){float R=0,Gg=0,B=0,A=0;
   for(int s=0;s<AA*AA;s++){float px=(x+(s%AA+.5f)/AA-W*.5f)*sc,py=(H-(y+(s/AA+.5f)/AA))*sc-.085f;
    V d=v(0,-sinf(pitch),-cosf(pitch)),up=v(0,cosf(pitch),-sinf(pitch));V ro=add(add(v(px,0,0),mul(up,py)),mul(d,-3));ro.y+=.0f;
    #define TB(p) v(cy*(p).x-sy*(p).z,(p).y,sy*(p).x+cy*(p).z)
    V o2=TB(ro),d2=TB(d);float t=1.9f;int m=0,hit=0;for(int i=0;i<90&&t<4.4f;i++){float q=map(add(o2,mul(d2,t)),&m);if(q<.0012f){hit=1;break;}t+=q*.92f;}
    if(!hit)continue;V p=add(o2,mul(d2,t));int mm;float e=.0015f;V n=nrm(v(map(v(p.x+e,p.y,p.z),&mm)-map(v(p.x-e,p.y,p.z),&mm),map(v(p.x,p.y+e,p.z),&mm)-map(v(p.x,p.y-e,p.z),&mm),map(v(p.x,p.y,p.z+e),&mm)-map(v(p.x,p.y,p.z-e),&mm)));
    V l=TB(L),l2=TB(L2);float sh=1,q=.02f;for(int i=0;i<18&&q<.9f;i++){float w=map(add(add(p,mul(n,.006f)),mul(l,q)),&mm);sh=mn(sh,9*w/q);if(sh<.01f)break;q+=cl(w,.02f,.12f);}sh=cl(sh,0,1);sh=sh*sh*(3-2*sh);
    float ao=0,k=1;for(int i=1;i<=4;i++){float h=.028f*i;ao+=(h-map(add(p,mul(n,h)),&mm))*k;k*=.7f;}ao=cl(1-3.4f*ao,.15f,1);
    float nl=dot(n,l);float df=cl(nl*.85f+.15f,0,1)*(.25f+.75f*sh);float hem=.5f+.5f*n.y;V vd=mul(d2,-1);float fre=powf(cl(1-dot(n,vd),0,1),3);float rim=cl(dot(n,l2),0,1)*(.25f+fre);
    V hv=nrm(add(l,vd));float gl=m==EYE?90:m==SHOE||m==GOLD||m==RED?45:m==HAIR?26:18,sp=powf(cl(dot(n,hv),0,1),gl)*sh*(m==EYE?.9f:m==SHOE||m==GOLD||m==RED?.45f:m==SKIN?.12f:m==HAIR?.12f:.04f);
    const float*C=COL[m];float lr=1.75f*df+ao*(.30f+.22f*hem),lg=1.62f*df+ao*(.28f+.24f*hem),lb=1.45f*df+ao*(.30f+.28f*hem);if(m==SKIN){lr+=.10f*ao;}
    float r=C[0]*lr+sp+rim*.55f*ao*(.3f+C[0]),g=C[1]*lg+sp+rim*.42f*ao*(.3f+C[1]),b=C[2]*lb+sp+rim*.32f*ao*(.3f+C[2]);
    #define TM(x) powf(cl((x)*(1+(x)*.12f)/(1+(x)*.42f),0,1),.4545f)
    R+=TM(r);Gg+=TM(g);B+=TM(b);A+=1;}
   unsigned char*w=img+(y*W+x)*4;if(A>0){w[0]=cl(R/A*255+.5f,0,255);w[1]=cl(Gg/A*255+.5f,0,255);w[2]=cl(B/A*255+.5f,0,255);w[3]=A/(AA*AA)*255+.5f;}else w[0]=w[1]=w[2]=w[3]=0;}
  fwrite(img,1,W*H*4,o);}
 return 0;}
