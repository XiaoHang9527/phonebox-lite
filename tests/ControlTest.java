package cn.duhang.phoneboxlite;
public final class ControlTest {
    static int passed;
    static void check(boolean v,String m){if(!v)throw new AssertionError(m);passed++;}
    public static void main(String[] args){
        for(String id:new String[]{"terminal","explorer","vscode","browser","spotify","calc","settings","snip","taskmgr","mute"}){
            check(!PanelActions.confirmShortcut(id,false,false,false),"routine shortcut");
            check(PanelActions.confirmShortcut(id,true,false,false),"hold confirmation");
            check(PanelActions.confirmShortcut(id,false,true,false),"confirm all");
            check(PanelActions.confirmShortcut(id,false,false,true),"cycle confirmation");
        }
        for(String id:new String[]{"lock","monitoroff","shutdown","restart","custom",null,""})check(PanelActions.confirmShortcut(id,false,false,false),"unknown/destructive confirmation");
        check("/api/media/next".equals(PanelActions.mediaPath("next")),"next");
        check("/api/media/prev".equals(PanelActions.mediaPath("prev")),"prev");
        check("/api/media/playpause".equals(PanelActions.mediaPath("playpause")),"play/pause");
        check("/api/volume?op=up".equals(PanelActions.mediaPath("up")),"volume up");
        check("/api/volume?op=down".equals(PanelActions.mediaPath("down")),"volume down");
        check("/api/volume?op=mute".equals(PanelActions.mediaPath("mute")),"mute");
        check(PanelActions.mediaPath("../run/lock")==null,"no arbitrary routing");
        for(float[] wh:new float[][]{{350,220},{155,220},{90,70},{200,100}}){
            PanelMediaControls g=new PanelMediaControls(wh[0],wh[1]);
            for(int i=0;i<6;i++){
                check(g.x(i)>=-.01f&&g.x(i)+g.size<=wh[0]+.01f,"media button horizontal bounds");
                check(g.y(i)>=-.01f&&g.y(i)+g.size<=wh[1]+.01f,"media button vertical bounds");
            }
            check(g.volumeCenter()-g.size*.60f>=g.x(4)+g.size-.01f,"percent after minus");
            check(g.volumeCenter()+g.size*.60f<=g.x(5)+.01f,"percent before plus");
        }
        System.out.println("ControlTest: "+passed+" assertions passed");
    }
}
