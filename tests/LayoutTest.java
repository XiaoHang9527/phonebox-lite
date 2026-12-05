package cn.duhang.phoneboxlite;
import org.json.*;
public final class LayoutTest {
    private static int passed;
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);passed++;}
    public static void main(String[] args) throws Exception {
        JSONObject payload;
        if(args.length>0){
            String json=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])),"UTF-8");
            payload=new JSONObject(json);
            PanelLayout actual=PanelLayout.parse(payload);
            PanelLayout.Page p=actual.page("");
            check(p!=null&&p.grid(false,6,6).items.size()>0,"official nonempty layout");
            if(args.length>1){
                check("Lite integration test".equals(p.title),"saved title");
                check(p.grid(false,6,6).items.get(0).rect.x==2,"saved x");
            }
            System.out.println("Official configuration: "+passed+" assertions passed");return;
        }
        payload=new JSONObject("{\"version\":\"1\",\"config\":{\"homePage\":\"b\",\"display\":{\"tabletRows\":true,\"appearance\":{\"font\":\"mono\",\"gap\":8,\"border\":false}},\"pages\":["
          +"{\"id\":\"a\",\"enabled\":false,\"widgets\":[]},"
          +"{\"id\":\"b\",\"title\":\"监控\",\"upright\":true,\"appearance\":{\"radius\":15},\"widgets\":["
          +"{\"type\":\"stat\",\"x\":10,\"y\":5,\"w\":5,\"h\":2,\"upright\":{\"x\":8,\"y\":0,\"w\":3,\"h\":3},\"appearance\":{\"fontScale\":125}},"
          +"{\"type\":\"chart\",\"x\":0,\"y\":7,\"w\":4,\"h\":2,\"options\":{\"metrics\":[\"cpu\",\"ram\"]}},"
          +"{\"type\":\"clock\",\"landscapeHidden\":true,\"upright\":{\"x\":0,\"y\":6,\"w\":6,\"h\":4}}]},"
          +"{\"id\":\"c\",\"widgets\":[{\"type\":\"chart\",\"x\":0,\"y\":0,\"w\":12,\"h\":2},{\"type\":\"media\",\"x\":0,\"y\":2,\"w\":3,\"h\":2},{\"type\":\"text\",\"x\":3,\"y\":2,\"w\":3,\"h\":2}]}"
          +"]}}");
        PanelLayout model=PanelLayout.parse(payload);
        check(model.pages.size()==2&&model.moreRows,"enabled pages and tablet setting");
        PanelLayout.Page page=model.page("removed");
        check("b".equals(page.id)&&"监控".equals(page.title),"fallback to home and title");
        PanelLayout.Grid g=page.grid(false,6,6);
        check(g.cols==12&&g.rows==6&&g.items.size()==1,"landscape bounds and hidden");
        PanelLayout.Place first=g.items.get(0);
        check(first.rect.x==10&&first.rect.w==2&&first.rect.h==1,"landscape clipping");
        check(first.widget.style.radius==15&&first.widget.style.gap==8&&first.widget.style.scale==125&&!first.widget.style.border&&first.widget.style.font.equals("mono"),"three-level style inheritance");
        g=page.grid(false,10,6);
        check(g.items.size()==2&&g.items.get(1).widget.chartMetrics.size()==2,"tablet rows and metric list");
        g=page.grid(true,6,6);
        check(g.cols==6&&g.items.size()==2&&g.items.get(0).rect.x==3,"explicit upright, clipped and hidden-landscape included");
        g=model.page("c").grid(true,6,6);
        check(g.items.size()==3&&g.items.get(0).rect.h==4&&g.items.get(1).rect.y==4&&g.items.get(2).rect.x==3,"automatic portrait area and collision packing");
        check(PanelLayout.parse(new JSONObject()).pages.isEmpty()&&PanelLayout.parse(null).page("")==null,"missing config fallback");
        payload.getJSONObject("config").getJSONArray("pages").getJSONObject(1).put("title","after save");
        check(PanelLayout.parse(payload).page("b").title.equals("after save"),"replace snapshot after editor save");
        System.out.println("LayoutTest: "+passed+" assertions passed");
    }
}
