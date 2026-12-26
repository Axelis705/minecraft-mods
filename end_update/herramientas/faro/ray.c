#include <stdio.h>
#include <stdlib.h>
#include <math.h>
#include <string.h>
#define H 256
#define N 201
static unsigned char v[H][N][N];
static float pal[22][3]={{0,0,0},{.86,.82,.88},{.74,.68,.78},{.95,.92,.86},{.72,.46,.27},{.36,.66,.58},{.13,.10,.18},{.20,.15,.28},{.40,.50,.72},{.62,.30,1.0},{.25,.80,1.0},{1.0,.38,.80},{1.0,.75,.35},{1,.96,.88},{.84,.84,.56},{.66,.66,.42},{.60,.38,.24},{.20,.12,.42},{.10,.20,.34},{.34,.08,.26},{.07,.06,.10},{.98,.80,.42}};
static float emi[22]={0,0,0,0,0,0,0,0,0,.50,.52,.50,.56,2.6,0,0,0,.16,.16,.20,0,.25};
static int g(int x,int y,int z){return x<0||z<0||y<0||x>=N||z>=N||y>=H?0:v[y][x][z];}
/* devuelve bloque; t, cara */
static int marcha(float ox,float oy,float oz,float dx,float dy,float dz,float max,float*t,int*cara,int*bx,int*by,int*bz){
  int x=floorf(ox),y=floorf(oy),z=floorf(oz),sx=dx>0?1:-1,sy=dy>0?1:-1,sz=dz>0?1:-1;
  float ax=fabsf(1/dx),ay=fabsf(1/dy),az=fabsf(1/dz),mx=((dx>0?x+1-ox:ox-x))*ax,my=((dy>0?y+1-oy:oy-y))*ay,mz=((dz>0?z+1-oz:oz-z))*az;float tt=0;int c=0;
  while(tt<max){int b=g(x,y,z);if(b&&tt>0){*t=tt;*cara=c;*bx=x;*by=y;*bz=z;return b;}
    if(mx<my&&mx<mz){tt=mx;mx+=ax;x+=sx;c=dx>0?0:1;}else if(my<mz){tt=my;my+=ay;y+=sy;c=dy>0?2:3;}else{tt=mz;mz+=az;z+=sz;c=dz>0?4:5;}}
  return 0;}
int main(int n,char**a){
  int W=atoi(a[1]),HH=atoi(a[2]);float cx=atof(a[3]),cy=atof(a[4]),cz=atof(a[5]),tx=atof(a[6]),ty=atof(a[7]),tz=atof(a[8]),fov=atof(a[9]);
  FILE*f=fopen("faro.bin","rb");fread(v,1,sizeof v,f);fclose(f);
  float fx=tx-cx,fy=ty-cy,fz=tz-cz,l=sqrtf(fx*fx+fy*fy+fz*fz);fx/=l;fy/=l;fz/=l;float rx=-fz,rz=fx,rl=hypotf(rx,rz);rx/=rl;rz/=rl;float ux=-rz*fy,uy=rz*fx-rx*fz,uz=rx*fy;
  float *im=calloc(W*HH*6,4);float k=tanf(fov*M_PI/360);float nn[6][3]={{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};
  float Lx=.45,Ly=.62,Lz=-.64;
  #pragma omp parallel for schedule(dynamic,4)
  for(int j=0;j<HH;j++){unsigned s=j*7919+13;for(int i=0;i<W;i++){float c[3]={0,0,0},e[3]={0,0,0};
   for(int m=0;m<4;m++){float u=((i+.25f+.5f*(m&1))/W*2-1)*k*W/HH,w=(1-(j+.25f+.5f*(m>>1))/HH*2)*k;float dx=fx+rx*u+ux*w,dy=fy+uy*w,dz=fz+rz*u+uz*w,dl=sqrtf(dx*dx+dy*dy+dz*dz);dx/=dl;dy/=dl;dz/=dl;
    float ox=cx,oy=cy,oz=cz,fu=1;for(int reb=0;reb<2;reb++){float t;int ca,bx,by,bz;int b=marcha(ox,oy,oz,dx,dy,dz,900,&t,&ca,&bx,&by,&bz);
     float sky[3]={.020,.012,.036};float yy=dy;for(int q=0;q<3;q++)sky[q]*=1.15f-.5f*fabsf(yy);
     if(!b){for(int q=0;q<3;q++)c[q]+=fu*sky[q];break;}
     float px=ox+dx*t,py=oy+dy*t,pz=oz+dz*t;float*no=nn[ca];
     float ao=0;for(int q=0;q<9;q++){int r1=rand_r(&s)%5-2,r2=rand_r(&s)%5-2,r3=rand_r(&s)%3+1;int X=bx+(int)no[0]*r3+(no[0]?0:r1),Y=by+(int)no[1]*r3+(no[1]?0:(no[0]?r2:r2)),Z=bz+(int)no[2]*r3+(no[2]?0:(no[0]?r1:(no[1]?r1:r1)));if(no[1]){X=bx+r1;Z=bz+r2;}else if(no[0]){Y=by+r1;Z=bz+r2;}else{X=bx+r1;Y=by+r2;}if(g(X,Y,Z))ao+=1;}ao=1-ao/9*.75f;
     float di=no[0]*Lx+no[1]*Ly+no[2]*Lz;float so=1;if(di>0){float t2;int c2,q1,q2,q3;if(marcha(px+no[0]*.02f,py+no[1]*.02f,pz+no[2]*.02f,Lx+.001f,Ly,Lz,260,&t2,&c2,&q1,&q2,&q3))so=.0;}else di=0;
     /* luz de la linterna */
     float qx=100.5-px,qy=235-py,qz=100.5-pz,ql=sqrtf(qx*qx+qy*qy+qz*qz);float dl2=(no[0]*qx+no[1]*qy+no[2]*qz)/ql;if(dl2<0)dl2=0;float lin=dl2*(60/(ql+18))*.55f;
     /* resplandor del mar hacia arriba y hacia abajo */
     float dm=fabsf(py-128.5f);float mar=expf(-dm/34)*.22f;float hi=.5f+.5f*no[1];float ha=((bx*73856093^by*19349663^bz*83492791)&255)/255.f*.12f+.94f;float te=0;
     float lej=1-expf(-(t+(reb?120:0))/1500);
     for(int q=0;q<3;q++){float al=pal[b][q]*ha;float amb[3]={.20,.155,.30},sol[3]={.70,.62,.92},cal[3]={1.0,.82,.62},mr[3]={.55,.55,1.0};float r=al*(ao*(amb[q]*(.55f+.55f*hi)+mar*mr[q])+di*so*sol[q]*.85f+lin*cal[q]);r+=pal[b][q]*emi[b];
      r=r*(1-lej)+sky[q]*lej;float pf=(b==8&&no[1]!=0&&reb==0)?.50f:1;c[q]+=fu*r*pf;if(emi[b]>.3f&&reb==0)e[q]+=pal[b][q]*emi[b];}
     if(b==8&&no[1]!=0&&reb==0){fu*=.62f;dy=-dy;ox=px;oy=py+no[1]*.01f;oz=pz;continue;}
     break;}}
   for(int q=0;q<3;q++){im[(j*W+i)*6+q]=c[q]/4;im[(j*W+i)*6+3+q]=e[q]/4;}}}
  f=fopen(a[10],"wb");fwrite(im,4,W*HH*6,f);fclose(f);}
