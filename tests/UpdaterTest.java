package cn.duhang.phoneboxlite;

import org.json.*;

public final class UpdaterTest {
    private static int checks;
    private static void eq(Object a,Object b,String m){if(a==null?b!=null:!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);checks++;}
    private static void ok(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}

    public static void main(String[] args)throws Exception{
        // Version normalization & semver comparison
        eq(PanelUpdater.normalizeVersion("v2.4.0"),"2.4.0","strip lowercase v");
        eq(PanelUpdater.normalizeVersion("V2.10.3"),"2.10.3","strip uppercase V");
        eq(PanelUpdater.normalizeVersion("2.4.0-rc1"),"2.4.0","strip prerelease suffix");
        eq(PanelUpdater.normalizeVersion("bad"),"","reject invalid version");
        ok(PanelUpdater.isNewer("2.4.0","2.4.1"),"patch bump is newer");
        ok(PanelUpdater.isNewer("2.4.9","2.10.0"),"multi-digit minor is newer");
        ok(PanelUpdater.isNewer("2.9.9","3.0.0"),"major bump is newer");
        ok(!PanelUpdater.isNewer("2.4.0","2.4.0"),"same version not newer");
        ok(!PanelUpdater.isNewer("2.4.0","2.3.9"),"older version not newer");

        // URL allowlist & security checks
        ok(PanelUpdater.allowedApiUrl(PanelUpdater.LATEST_API_URL),"official latest API allowed");
        ok(!PanelUpdater.allowedApiUrl("https://api.github.com/repos/evil/repo/releases/latest"),"foreign repo API rejected");
        ok(PanelUpdater.allowedDownloadUrl("https://github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/PhoneBox-Lite-2.4.1.apk"),"official release download allowed");
        ok(PanelUpdater.allowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123?token=abc"),"githubusercontent CDN allowed");
        ok(PanelUpdater.allowedDownloadUrl("https://release-assets.githubusercontent.com/github-production-release-asset/456"),"release-assets CDN allowed");
        ok(!PanelUpdater.allowedDownloadUrl("http://github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/a.apk"),"cleartext HTTP rejected");
        ok(!PanelUpdater.allowedDownloadUrl("https://github.com/other/repo/releases/download/v2.4.1/a.apk"),"other repo download rejected");
        ok(!PanelUpdater.allowedDownloadUrl("https://evil.example.com/PhoneBox-Lite-2.4.1.apk"),"arbitrary host rejected");
        ok(!PanelUpdater.allowedDownloadUrl("https://github.com:8443/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/a.apk"),"custom port rejected");
        ok(!PanelUpdater.allowedDownloadUrl("https://user@github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/a.apk"),"userinfo rejected");

        // SHA-256 digest & SHA256SUMS parsing
        String sampleSha="0cf0a98db2ab617ab59d154582aca499a261df410cb644348e2fdc6e388c8be4";
        eq(PanelUpdater.extractDigestSha256("sha256:"+sampleSha.toUpperCase()),sampleSha,"extract sha256 digest");
        eq(PanelUpdater.extractDigestSha256("md5:1234"),"","reject non-sha256 digest");
        String sums=sampleSha+"  PhoneBox-Lite-2.4.1.apk\nf4ea8d5f410b050906f71893c0cae11a85ebe1c4d6e4feab52a6c8a0ecc4a590  PhoneBox-Lite-2.4.1.zip\n";
        eq(PanelUpdater.parseSha256Sums(sums,"PhoneBox-Lite-2.4.1.apk"),sampleSha,"parse matching APK sha256");
        eq(PanelUpdater.parseSha256Sums(sums,"missing.apk"),"","missing filename returns empty");

        // Parse GitHub Releases API JSON
        JSONObject rel=new JSONObject()
            .put("tag_name","v2.4.1")
            .put("name","PhoneBox Lite v2.4.1")
            .put("draft",false)
            .put("prerelease",false)
            .put("html_url","https://github.com/XiaoHang9527/phonebox-lite/releases/tag/v2.4.1")
            .put("body","# Title\n## 中文说明\n- **在线更新**：支持自动检测。\n- 修复若干问题。\n## Downloads\n- APK")
            .put("assets",new JSONArray()
                .put(new JSONObject()
                    .put("name","PhoneBox-Lite-2.4.1.zip")
                    .put("size",1175328)
                    .put("browser_download_url","https://github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/PhoneBox-Lite-2.4.1.zip"))
                .put(new JSONObject()
                    .put("name","PhoneBox-Lite-2.4.1.apk")
                    .put("size",420000)
                    .put("digest","sha256:"+sampleSha)
                    .put("browser_download_url","https://github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/PhoneBox-Lite-2.4.1.apk"))
                .put(new JSONObject()
                    .put("name","SHA256SUMS-2.4.1.txt")
                    .put("size",182)
                    .put("browser_download_url","https://github.com/XiaoHang9527/phonebox-lite/releases/download/v2.4.1/SHA256SUMS-2.4.1.txt")));
        PanelUpdater.ReleaseInfo info=PanelUpdater.parseLatestRelease(rel);
        ok(info!=null,"parsed valid release");
        eq(info.version,"2.4.1","parsed version");
        eq(info.apkName,"PhoneBox-Lite-2.4.1.apk","picked APK asset");
        eq(info.apkSize,420000L,"parsed APK size");
        eq(info.expectedSha256,sampleSha,"extracted digest sha256");
        ok(info.checksumUrl.endsWith("SHA256SUMS-2.4.1.txt"),"extracted checksum URL");
        ok(info.notes.contains("在线更新")&&!info.notes.contains("Downloads"),"extracted Chinese release notes section");

        // Draft and prerelease must be ignored
        ok(PanelUpdater.parseLatestRelease(new JSONObject(rel.toString()).put("draft",true))==null,"draft ignored");
        ok(PanelUpdater.parseLatestRelease(new JSONObject(rel.toString()).put("prerelease",true))==null,"prerelease ignored");

        // Auto-check cadence & reminder dedup
        long now=10_000_000_000L;
        ok(PanelUpdater.shouldAutoCheck(true,now,0,0),"first auto check runs");
        ok(!PanelUpdater.shouldAutoCheck(false,now,0,0),"disabled auto check skipped");
        ok(!PanelUpdater.shouldAutoCheck(true,now,now-1000L,0),"recent check skipped");
        ok(PanelUpdater.shouldAutoCheck(true,now,now-PanelUpdater.CHECK_INTERVAL_MS-1,0),"check due after 6h");
        ok(!PanelUpdater.shouldAutoCheck(true,now,0,now-1000L),"recent failure backs off");
        ok(PanelUpdater.shouldAutoCheck(true,now,0,now-PanelUpdater.RETRY_INTERVAL_MS-1),"retry allowed after 30m");

        ok(PanelUpdater.shouldRemind("2.4.0",info,"",""),"remind for newer version");
        ok(!PanelUpdater.shouldRemind("2.4.1",info,"",""),"do not remind for same version");
        ok(!PanelUpdater.shouldRemind("2.4.0",info,"2.4.1",""),"do not remind if ignored");
        ok(!PanelUpdater.shouldRemind("2.4.0",info,"","2.4.1"),"do not remind twice for same version");
        ok(PanelUpdater.shouldRemind("2.4.0",info,"2.4.0","2.3.9"),"remind when newer than ignored/reminded");

        // Formatting & TLS socket factory initialization with all 6 bundled official root CAs
        eq(PanelUpdater.formatBytes(414168L),"404 KB","format KB");
        eq(PanelUpdater.formatBytes(1572864L),"1.50 MB","format MB");
        ok(UpdateClient.sslSocketFactory()!=null,"UpdateClient TLS 1.2 socket factory loads all bundled Root CAs cleanly");

        System.out.println("UpdaterTest: "+checks+" assertions passed");
    }
}
