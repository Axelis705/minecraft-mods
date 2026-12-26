#include <stdio.h>
#include <stdlib.h>
#include <math.h>
#include <string.h>
#define H 256
#define N 201
static unsigned char v[H][N][N],T[256][3][16][16][4],L[H][N][N];static int I[256][4];
static int g(int x,int y,int z){return x<0||z<0||y<0||x>=N||z>=N||y>=H?0:v[y][x][z];}
static int luz(int x,int y,int z){return x<0||z<0||y<0||x>=N||z>=N||y>=H?0:L[y][x][z];}
static int opaco(int b){return b>1&&I[b][3]==0&&I[b][1]==0&&I[b][0]==255;}
static void luces(){static int q[H*N*N*2][3];int a=0,n=0;for(int y=0;y<H;y++)for(int x=0;x<N;x++)for(int z=0;z<N;z++){int l=I[v[y][x][z]][2];if(v[y][x][z]>1&&l){L[y][x][z]=l;q[n][0]=x;q[n][1]=y;q[n++][2]=z;}}
 int d[6][3]={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};while(a<n){int x=q[a][0],y=q[a][1],z=q[a++][2],l=L[y][x][z]-1;if(l<1)continue;for(int i=0;i<6;i++){int X=x+d[i][0],Y=y+d[i][1],Z=z+d[i][2];if(X<0||Y<0||Z<0||X>=N||Z>=N||Y>=H||opaco(v[Y][X][Z])||L[Y][X][Z]>=l)continue;L[Y][X][Z]=l;if(n<H*N*N*2){q[n][0]=X;q[n][1]=Y;q[n++][2]=Z;}}}}
int main(int nn,char**a){int W=atoi(a[1]),HH=atoi(a[2]);float cx=atof(a[3]),cy=atof(a[4]),cz=atof(a[5]),tx=atof(a[6]),ty=atof(a[7]),tz=atof(a[8]),fov=atof(a[9]);
 FILE*f=fopen("faro.bin","rb");fread(v,1,sizeof v,f);fclose(f);f=fopen("tex.bin","rb");fread(T,1,sizeof T,f);fclose(f);f=fopen("info.bin","rb");fread(I,1,sizeof I,f);fclose(f);luces();
 float fx=tx-cx,fy=ty-cy,fz=tz-cz,l=sqrtf(fx*fx+fy*fy+fz*fz);fx/=l;fy/=l;fz/=l;float rx=-fz,rz=fx,rl=hypotf(rx,rz);rx/=rl;rz/=rl;float ux=-rz*fy,uy=rz*fx-rx*fz,uz=rx*fy,k=tanf(fov*M_PI/360);float*im=calloc(W*HH*3,4);
 #pragma omp parallel for schedule(dynamic,4)
 for(int j=0;j<HH;j++)for(int i=0;i<W;i++){float c[3]={0};for(int m=0;m<4;m++){float u=((i+.25f+.5f*(m&1))/W*2-1)*k*W/HH,w=(1-(j+.25f+.5f*(m>>1))/HH*2)*k;float d[3]={fx+rx*u+ux*w,fy+uy*w,fz+rz*u+uz*w};float dl=sqrtf(d[0]*d[0]+d[1]*d[1]+d[2]*d[2]);for(int q=0;q<3;q++){d[q]/=dl;if(fabsf(d[q])<1e-6)d[q]=1e-6;}
  float o[3]={cx*2,cy*2,cz*2};int p[3],s[3];float ad[3],mx[3];for(int q=0;q<3;q++){p[q]=floorf(o[q]);s[q]=d[q]>0?1:-1;ad[q]=fabsf(1/d[q]);mx[q]=(d[q]>0?p[q]+1-o[q]:o[q]-p[q])*ad[q];}
  float fu=1,t=0;int e=0,antes=-1,ap[3]={-9,-9,-9};int fin=0;while(t<1000){int x=p[0]>>1,y=p[1]>>1,z=p[2]>>1;int b=g(x,y,z);int sub=(p[0]&1)|(p[2]&1)<<1|(p[1]&1)<<2;
    int nuevo=x!=ap[0]||y!=ap[1]||z!=ap[2];
    if(b>1&&I[b][3]!=2&&(I[b][0]>>sub&1)&&t>0&&(I[b][3]==0)&&!(I[b][1]&&(b==antes||!nuevo))){float h[3]={o[0]+d[0]*t,o[1]+d[1]*t,o[2]+d[2]*t};for(int q=0;q<3;q++)h[q]*=.5f;float U,V;int cara;if(e==1){cara=d[1]>0?2:1;U=h[0]-floorf(h[0]);V=h[2]-floorf(h[2]);}else{cara=0;V=1-(h[1]-floorf(h[1]));U=e==0?h[2]-floorf(h[2]):h[0]-floorf(h[0]);}
      unsigned char*tx_=T[b][cara][(int)(V*15.99f)][(int)(U*15.99f)];float al=I[b][1]?(tx_[3]/255.f):tx_[3]>20?1:0;if(al>0){int X=x,Y=y,Z=z;if(I[b][0]==255&&!I[b][1]){if(e==0)X-=s[0];else if(e==1)Y-=s[1];else Z-=s[2];}int li=luz(X,Y,Z);if(I[b][2]>li)li=I[b][2];float lf=li/15.f,br=lf/(4-3*lf);float som=e==1?(d[1]>0?.5f:1):e==0?.6f:.8f;
       /* sombra de esquina */ float ao=1;if(!I[b][1]&&I[b][0]==255){float fa=h[0]-floorf(h[0]),fb=e==1?h[2]-floorf(h[2]):h[1]-floorf(h[1]);if(e==0)fa=h[2]-floorf(h[2]);int n1=fa>.5f?1:-1,n2=fb>.5f?1:-1;int A1,A2,A3;if(e==1){A1=opaco(g(X+n1,Y,Z));A2=opaco(g(X,Y,Z+n2));A3=opaco(g(X+n1,Y,Z+n2));}else if(e==0){A1=opaco(g(X,Y,Z+n1));A2=opaco(g(X,Y+n2,Z));A3=opaco(g(X,Y+n2,Z+n1));}else{A1=opaco(g(X+n1,Y,Z));A2=opaco(g(X,Y+n2,Z));A3=opaco(g(X+n1,Y+n2,Z));}float wa=fabsf(fa-.5f)*2,wb=fabsf(fb-.5f)*2;ao=1-.32f*(A1*wa+A2*wb)*.8f-(A3?.15f*wa*wb:0);if(ao<.3f)ao=.3f;}
       float base[3]={.27f,.27f,.30f},cal[3]={1.0f,.93f,.80f};float ni=1-expf(-t/900);float sky[3]={.030f,.022f,.042f};
       for(int q=0;q<3;q++){float r=powf(tx_[q]/255.f,2.2f);float lu=base[q]+br*cal[q]*1.05f;if(I[b][2])lu=1.5f;float z_=powf(r,1/2.2f)*lu*som*ao;if(I[b][2])z_=tx_[q]/255.f*1.25f;c[q]+=fu*al*(z_*(1-ni)+sky[q]*ni);}fu*=1-al;antes=I[b][1]?b:-1;if(fu<.02f){fin=1;break;}}
    }else if(b<=1||I[b][3])antes=-1;else if(!I[b][1])antes=-1;
    ap[0]=x;ap[1]=y;ap[2]=z;e=mx[0]<mx[1]?(mx[0]<mx[2]?0:2):(mx[1]<mx[2]?1:2);t=mx[e];mx[e]+=ad[e];p[e]+=s[e];
    if((p[1]<0&&d[1]<0)||(p[1]>512&&d[1]>0))break;}
  if(!fin){c[0]+=fu*.030f;c[1]+=fu*.022f;c[2]+=fu*.042f;}}
  for(int q=0;q<3;q++)im[(j*W+i)*3+q]=c[q]/4;}
 unsigned char*o=malloc(W*HH*3);for(int i=0;i<W*HH*3;i++){float x=im[i];o[i]=x>1?255:x*255;}f=fopen(a[10],"wb");fprintf(f,"P6 %d %d 255\n",W,HH);fwrite(o,1,W*HH*3,f);fclose(f);}
