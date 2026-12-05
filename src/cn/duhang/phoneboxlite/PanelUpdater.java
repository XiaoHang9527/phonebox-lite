package cn.duhang.phoneboxlite;

import java.net.URL;
import java.util.Locale;
import org.json.*;

/**
 * Pure-Java GitHub Releases online updater model, semver comparison, URL allowlist,
 * SHA-256 parsing, and reminder policy. Zero Android dependencies, fully unit-testable.
 */
final class PanelUpdater {
    static final String REPO="XiaoHang9527/phonebox-lite";
    static final String LATEST_API_URL="https://api.github.com/repos/"+REPO+"/releases/latest";
    static final String RELEASES_PAGE_URL="https://github.com/"+REPO+"/releases/latest";
    static final long CHECK_INTERVAL_MS=6L*60L*60L*1000L;
    static final long RETRY_INTERVAL_MS=30L*60L*1000L;
    static final long MAX_APK_BYTES=20L*1024L*1024L;

    static final class ReleaseInfo {
        final String version, tagName, title, notes, htmlUrl;
        final String apkName, apkUrl, checksumUrl, expectedSha256;
        final long apkSize;

        ReleaseInfo(String version,String tagName,String title,String notes,String htmlUrl,
                    String apkName,String apkUrl,long apkSize,String expectedSha256,String checksumUrl){
            this.version=version;this.tagName=tagName;this.title=title;this.notes=notes;this.htmlUrl=htmlUrl;
            this.apkName=apkName;this.apkUrl=apkUrl;this.apkSize=apkSize;
            this.expectedSha256=expectedSha256==null?"":expectedSha256.toLowerCase(Locale.US);
            this.checksumUrl=checksumUrl==null?"":checksumUrl;
        }

        ReleaseInfo withSha256(String sha){
            return new ReleaseInfo(version,tagName,title,notes,htmlUrl,apkName,apkUrl,apkSize,sha,checksumUrl);
        }
    }

    static String normalizeVersion(String raw){
        if(raw==null)return "";
        String s=raw.trim();
        if(s.startsWith("v")||s.startsWith("V"))s=s.substring(1).trim();
        int dash=s.indexOf('-');
        if(dash>0)s=s.substring(0,dash);
        return s.matches("\\d+\\.\\d+\\.\\d+")?s:"";
    }

    static int compareVersions(String a,String b){
        String va=normalizeVersion(a), vb=normalizeVersion(b);
        if(va.isEmpty()||vb.isEmpty())return 0;
        String[] pa=va.split("\\."), pb=vb.split("\\.");
        for(int i=0;i<3;i++){
            int na=Integer.parseInt(pa[i]), nb=Integer.parseInt(pb[i]);
            if(na!=nb)return na<nb?-1:1;
        }
        return 0;
    }

    static boolean isNewer(String currentVersion,String candidateVersion){
        return compareVersions(candidateVersion,currentVersion)>0;
    }

    static boolean allowedApiUrl(String raw){
        return LATEST_API_URL.equals(raw);
    }

    static boolean allowedDownloadUrl(String raw){
        if(raw==null||raw.isEmpty()||raw.contains("\r")||raw.contains("\n"))return false;
        try{
            URL u=new URL(raw);
            if(!"https".equalsIgnoreCase(u.getProtocol())||u.getPort()!=-1||u.getUserInfo()!=null)return false;
            String host=u.getHost();
            if(host==null||host.isEmpty())return false;
            String h=host.toLowerCase(Locale.US);
            if("github.com".equals(h)){
                String p=u.getPath();
                return p!=null&&p.startsWith("/"+REPO+"/releases/download/");
            }
            if("api.github.com".equals(h)){
                String p=u.getPath();
                return p!=null&&p.startsWith("/repos/"+REPO+"/releases/");
            }
            return "objects.githubusercontent.com".equals(h)
                ||"release-assets.githubusercontent.com".equals(h)
                ||h.endsWith(".githubusercontent.com")
                ||h.endsWith(".githubassets.com");
        }catch(Exception e){return false;}
    }

    static boolean validSha256(String hex){
        return hex!=null&&hex.trim().matches("[0-9a-fA-F]{64}");
    }

    static String extractDigestSha256(String digest){
        if(digest==null)return "";
        String s=digest.trim();
        if(s.toLowerCase(Locale.US).startsWith("sha256:"))s=s.substring(7).trim();
        return validSha256(s)?s.toLowerCase(Locale.US):"";
    }

    static String parseSha256Sums(String body,String fileName){
        if(body==null||fileName==null||fileName.isEmpty())return "";
        for(String line:body.split("\\r?\\n")){
            String trimmed=line.trim();
            if(trimmed.isEmpty())continue;
            String[] parts=trimmed.split("\\s+",2);
            if(parts.length<2)continue;
            String hash=parts[0].trim(), name=parts[1].trim();
            if(name.startsWith("*"))name=name.substring(1).trim();
            if(fileName.equals(name)&&validSha256(hash))return hash.toLowerCase(Locale.US);
        }
        return "";
    }

    static ReleaseInfo parseLatestRelease(JSONObject json){
        if(json==null)return null;
        if(json.optBoolean("draft",false)||json.optBoolean("prerelease",false))return null;
        String tag=json.optString("tag_name","").trim();
        String ver=normalizeVersion(tag);
        if(ver.isEmpty())return null;
        String title=json.optString("name","").trim();
        if(title.isEmpty())title="PhoneBox Lite v"+ver;
        String htmlUrl=json.optString("html_url","").trim();
        if(!htmlUrl.startsWith("https://github.com/"+REPO+"/"))htmlUrl=RELEASES_PAGE_URL;
        String notes=summarizeNotes(json.optString("body",""),600);

        JSONArray assets=json.optJSONArray("assets");
        if(assets==null||assets.length()==0)return null;
        String expectedApk="PhoneBox-Lite-"+ver+".apk";
        String apkName="", apkUrl="", sha="", checksumUrl="";
        long apkSize=0;
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.optJSONObject(i);
            if(a==null)continue;
            String name=a.optString("name","").trim();
            String url=a.optString("browser_download_url","").trim();
            long size=a.optLong("size",0);
            if(!allowedDownloadUrl(url))continue;
            if(name.toLowerCase(Locale.US).endsWith(".apk")&&size>0&&size<=MAX_APK_BYTES){
                boolean exact=expectedApk.equalsIgnoreCase(name);
                if(apkUrl.isEmpty()||exact){
                    apkName=name;apkUrl=url;apkSize=size;
                    sha=extractDigestSha256(a.optString("digest",""));
                }
            }else if(name.toUpperCase(Locale.US).startsWith("SHA256SUMS")&&name.toLowerCase(Locale.US).endsWith(".txt")){
                if(checksumUrl.isEmpty()||name.contains(ver))checksumUrl=url;
            }
        }
        if(apkUrl.isEmpty())return null;
        return new ReleaseInfo(ver,tag,title,notes,htmlUrl,apkName,apkUrl,apkSize,sha,checksumUrl);
    }

    static String summarizeNotes(String raw,int maxLen){
        if(raw==null)return "";
        String cleaned=raw.replace("\r\n","\n").replace("\r","\n").trim();
        // Prefer Chinese section if present, otherwise keep top summary
        int cn=cleaned.indexOf("## 中文说明");
        if(cn>=0){
            String part=cleaned.substring(cn+7).trim();
            int next=part.indexOf("\n## ");
            if(next>0)part=part.substring(0,next).trim();
            if(!part.isEmpty())cleaned=part;
        }
        StringBuilder sb=new StringBuilder();
        for(String line:cleaned.split("\n")){
            String t=line.trim();
            if(t.isEmpty())continue;
            t=t.replace("**","").replace("`","");
            if(t.startsWith("### "))t=t.substring(4);
            else if(t.startsWith("## "))t=t.substring(3);
            else if(t.startsWith("# "))t=t.substring(2);
            if(sb.length()>0)sb.append('\n');
            sb.append(t);
            if(sb.length()>=maxLen)break;
        }
        String out=sb.toString();
        return out.length()>maxLen?out.substring(0,maxLen-1)+"…":out;
    }

    static boolean shouldAutoCheck(boolean enabled,long nowWall,long lastCheckWall,long lastFailWall){
        if(!enabled||nowWall<=0)return false;
        if(lastFailWall>0&&nowWall>=lastFailWall&&nowWall-lastFailWall<RETRY_INTERVAL_MS)return false;
        if(lastCheckWall>0&&nowWall>=lastCheckWall&&nowWall-lastCheckWall<CHECK_INTERVAL_MS)return false;
        return true;
    }

    static boolean shouldRemind(String currentVersion,ReleaseInfo info,String ignoredVersion,String remindedVersion){
        if(info==null||!isNewer(currentVersion,info.version))return false;
        if(info.version.equals(normalizeVersion(ignoredVersion)))return false;
        if(info.version.equals(normalizeVersion(remindedVersion)))return false;
        return true;
    }

    static String formatBytes(long bytes){
        if(bytes<=0)return "未知大小";
        if(bytes>=1024L*1024L)return String.format(Locale.US,"%.2f MB",bytes/(1024.0*1024.0));
        return Math.max(1L,(bytes+512L)/1024L)+" KB";
    }
}
