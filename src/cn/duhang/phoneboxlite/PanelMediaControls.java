package cn.duhang.phoneboxlite;

/** Native button geometry shared by the renderer and tests, including narrow portrait widgets. */
final class PanelMediaControls {
    final float w,h,size,left;final boolean split;
    PanelMediaControls(float w,float h){
        this.w=w;this.h=h;split=w<190&&h>=105;
        size=Math.max(.1f,Math.min(h*(split?.20f:.26f),w/(split?4.25f:7.25f)));
        left=(w-size*(split?4.25f:7.25f))/2;
    }
    float x(int index){
        if(split){if(index<3)return (w-size*3)/2+index*size;return left+(index==3?0:index==4?size:size*3.25f);}
        return left+size*(index==5?6.25f:index);
    }
    float y(int index){return h*(split?(index<3?.64f:.88f):.86f)-size/2;}
    float volumeCenter(){return left+size*(split?2.625f:5.625f);}
    float volumeY(){return h*(split?.88f:.86f);}
}
