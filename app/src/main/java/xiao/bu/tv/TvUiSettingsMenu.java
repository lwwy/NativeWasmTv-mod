package xiao.bu.tv;
import android.os.Bundle;
import xiao.bu.tv.skin.TvUi;

/** One settings model for every theme; the renderer owns only its appearance. */
final class TvUiSettingsMenu implements TvUi.Events {
    interface Host {Bundle state();Bundle groups();void group(String id,boolean visible);void setting(String key,Object value);void source(int index);void navigate(String destination);}
    private final Host host;private final TvUiMenu menu;
    // [tv-build] The TV menu is not used as a browser entry point; keep this index
    // in range (0-8) so any legacy navigate() callback falls back safely.
    static final int BROWSER_CATEGORY=0;
    private Bundle groupChoices;
    // [tv-build] TV-oriented menu: 9 categories, all useful on a big screen with a
    // remote. Kept: source/ratio/decode/timeout/channels/display(网速+调试)/ui-size/
    // theme + import(导入直播源). Removed as too technical or TV-irrelevant: 版本信息/渲染方式/偏好设置.
    // Functionality is only hidden from the UI, not disabled in the app.
    private static final String[] keys={"source","ratio","decode","timeout","channels","display","ui-size","theme","import"};
    private static final String[] titles={"线路选择","画面比例","解码方式","超时换源","频道管理","显示设置","界面大小","界面主题","导入直播源"};
    TvUiSettingsMenu(Host host,TvUiMenu menu){this.host=host;this.menu=menu;}
    Bundle initial(){Bundle b=new Bundle();b.putStringArray("categories",titles);return b;}
    private static Bundle choices(String[] items,int selected){Bundle b=new Bundle();b.putStringArray("items",items);b.putInt("selected",selected);return b;}
    private static String check(String title,boolean checked){return title+(checked?" ●":" ○");}
    public Bundle options(int category){Bundle s=host.state();if(category<0||category>=keys.length)return choices(new String[0],-1);String key=keys[category];
        if("source".equals(key)){int count=s.getInt("sources");String[] names=s.getStringArray("sourceNames");String[] rows=new String[count];for(int i=0;i<count;i++)rows[i]=names!=null&&i<names.length?names[i]:"线路"+(i+1);return choices(rows,s.getInt("source"));}
        if("ratio".equals(key)){String mode=s.getString("ratio");return choices(android.os.Build.VERSION.SDK_INT>=24?new String[]{"原始比例","全屏显示","18:9","16:9","4:3","裁剪","背景模糊"}:new String[]{"原始比例","全屏显示","18:9","16:9","4:3","裁剪"},"stretch".equals(mode)?1:"18:9".equals(mode)?2:"16:9".equals(mode)?3:"4:3".equals(mode)?4:"fill".equals(mode)?5:"blur".equals(mode)&&android.os.Build.VERSION.SDK_INT>=24?6:0);}
        if("decode".equals(key)){String mode=s.getString("decode");return choices(new String[]{"智能硬解","硬件解码","软件解码"},"hardware".equals(mode)?1:"software".equals(mode)?2:0);}
        if("timeout".equals(key))return choices(new String[]{"关闭","5 秒换源","10 秒换源","15 秒换源","20 秒换源","25 秒换源","30 秒换源"},SourceSwitchTimeout.valid(s.getInt("timeout"))?s.getInt("timeout")/5:0);
        if("channels".equals(key)){
            groupChoices=host.groups();String[] names=groupChoices.getStringArray("names");boolean[] shown=groupChoices.getBooleanArray("visible");
            String[] rows=new String[names.length];for(int i=0;i<names.length;i++)rows[i]=check(names[i],shown[i]);
            return choices(rows,-1);
        }
        // [tv-build] display: keep 显示网速/调试信息.
        if("display".equals(key))return choices(new String[]{check("显示网速",s.getBoolean("speed")),check("调试信息",s.getBoolean("debug"))},-1);
        // [tv-build] 界面大小: inline the six scale modes.
        if("ui-size".equals(key)){
            String[] labels={"80%","90%","100%","125%","150%","200%"};
            String[] modes={"small","slightly_small","standard","large","extra_large","extra_extra_large"};
            int selected=0;for(int i=0;i<modes.length;i++)if(modes[i].equals(s.getString("uiScale")))selected=i;
            return choices(labels,selected);
        }
        // [tv-build] 界面主题: hide 原版界面(builtin), only expose ui2-ui6.
        // builtin stays as the internal crash-safe fallback (never offered here).
        if("theme".equals(key)){
            String[] allIds=TvUiPlugin.IDS;String[] allNames=TvUiPlugin.NAMES;
            String[] ids=new String[allIds.length-1];String[] names=new String[allNames.length-1];
            System.arraycopy(allIds,1,ids,0,ids.length);
            System.arraycopy(allNames,1,names,0,names.length);
            String current=s.getString("themeId");
            int selected=0;for(int i=0;i<ids.length;i++)if(ids[i].equals(current))selected=i;
            if("builtin".equals(current)||current.isEmpty())selected=2; // default to ui3 (蓝色卡片)
            return choices(names,selected);
        }
        // [tv-build] 导入直播源: informational row; action() handles the click.
        if("import".equals(key))return choices(new String[]{"从本地文件导入 m3u / txt"},0);
        return choices(new String[0],-1);
    }
    public void action(int category,int option){if(category<0||category>=keys.length)return;Bundle s=host.state();String key=keys[category];
        if("channels".equals(key)){
            if(groupChoices==null)options(category);String[] ids=groupChoices.getStringArray("ids");boolean[] shown=groupChoices.getBooleanArray("visible");
            if(option>=0&&option<ids.length)host.group(ids[option],!shown[option]);return;
        }
        if(option<0||option>=("source".equals(key)?s.getInt("sources"):options(category).getStringArray("items").length))return;
        if("source".equals(key)){menu.dismiss();host.source(option);}
        else if("ratio".equals(key))host.setting("videoScaleMode",new String[]{"fit","stretch","18:9","16:9","4:3","fill","blur"}[option]);
        else if("decode".equals(key))host.setting("decodeMode",new String[]{"auto","hardware","software"}[option]);
        else if("timeout".equals(key))host.setting("autoSwitchSourceSeconds",option*5);
        // [tv-build] display: 0=网速, 1=调试.
        else if("display".equals(key)){if(option==0)host.setting("showNetworkSpeed",!s.getBoolean("speed"));else if(option==1)host.setting("showDebugInfo",!s.getBoolean("debug"));}
        // [tv-build] 界面大小: map inline option to the six scale modes.
        else if("ui-size".equals(key)){String[] modes={"small","slightly_small","standard","large","extra_large","extra_extra_large"};if(option>=0&&option<modes.length)host.setting("uiScaleMode",modes[option]);}
        // [tv-build] 界面主题: options are ui2-ui6 (builtin hidden); +1 offset into IDS.
        else if("theme".equals(key)){int idx=option+1;if(idx>=1&&idx<TvUiPlugin.IDS.length)go("style:"+TvUiPlugin.IDS[idx]);}
        // [tv-build] 导入直播源: open the in-app local file picker (no web backend).
        else if("import".equals(key)){go("import");}
    }
    private void go(String where){menu.dismiss();host.navigate(where);}
    public void dismiss(){menu.dismiss();}
}
