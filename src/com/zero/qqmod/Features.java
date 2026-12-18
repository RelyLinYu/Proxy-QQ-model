package com.zero.qqmod;

import java.util.ArrayList;
import java.util.List;

/** 第一批 16 条功能。顺序即编号顺序。 */
public final class Features {

    public static final List<Feature> ALL = new ArrayList<Feature>();

    static {
        // 聊天与消息
        ALL.add(new Feature("消息增强", "block_revoke", "防撤回", "对方撤回后，本机列表里仍保留原文"));
        ALL.add(new Feature("消息增强", "repeat", "复读", "双击按钮进行复读"));
        ALL.add(new Feature("消息增强", "show_msg_time", "显示消息时间",
                "在消息左下角显示完整发送时间"));
        ALL.add(new Feature("消息增强", "show_sender_version", "显示QQ版本设备",
                "在消息时间后显示发送者使用的QQ客户端与版本"));
        ALL.add(new Feature("消息增强", "show_at_target", "显示艾特对象",
                "点击消息中的艾特对象可直接进入其资料页"));
        ALL.add(new Feature("消息增强", "batch_revoke", "批量撤回", "超过 10 条时自动分组撤回"));
        ALL.add(new Feature("消息增强", "edit_local_text", "改本地文本", "只改本机显示，不发给对方"));
        ALL.add(new Feature("消息增强", "translator", "翻译机",
                "输入“标记 + 内容”并发送，自动翻译成指定语言"));
        ALL.add(new Feature("消息增强", "translate_enhance", "翻译增强",
                "图片混排消息也可使用 QQ 翻译；忽略开头艾特内容判断翻译方向"));
        ALL.add(new Feature("消息增强", "custom_dice", "自定义骰子/篮球/猜拳",
                "发送骰子、猜拳或投篮时，自定义本次动画结果"));
        ALL.add(new Feature("消息增强", "quote_record", "发言记录",
                "长按群文本消息，生成包含头像、昵称、时间和群名的发言卡片"));
        ALL.add(new Feature("消息增强", "ark_builder", "构造 Ark 卡片",
                "按分类选择卡片构造工具，内含 JSON 发送器，仅可在聊天页发送"));
        ALL.add(new Feature("消息增强", "pb_builder", "构造 PB 卡片",
                "内含 PB 发送器和模板"));
        ALL.add(new Feature("消息增强", "card_parser", "卡片解析",
                "长按 Ark 卡片查看、复制其 JSON，也可发送到当前会话"));
        ALL.add(new Feature("消息增强", "image_ai_tag", "图片自动加 AI Tag",
                "单独发送一张图片时附加 AI 图片标识"));
        ALL.add(new Feature("消息增强", "dragon_tag", "消息自动加接龙 Tag",
                "发送消息时附加群接龙标识"));
        ALL.add(new Feature("语音与媒体", "voice_to_text", "语音自动转文字", "收到语音自动转成文字显示"));
        ALL.add(new Feature("语音与媒体", "voice_forward", "语音转发", "语音长按菜单显示原生转发"));
        ALL.add(new Feature("语音与媒体", "emotion_as_picture", "以图片方式打开表情包",
                "点击表情包时使用普通图片预览，方便保存"));
        ALL.add(new Feature("语音与媒体", "image_deobfuscate", "图片解混淆",
                "长按图片，按小番茄 Gilbert Curve 算法解混淆"));
        ALL.add(new Feature("语音与媒体", "image_controller", "图片控制器",
                "选图后先写入可编辑的图片代码，可用 px 调整发送尺寸"));
        ALL.add(new Feature("语音与媒体", "video_to_bubble", "视频转泡泡消息",
                "发送视频时自动转换为可在聊天气泡内播放的消息"));
        ALL.add(new Feature("语音与媒体", "force_speaker", "语音强制免提",
                "语音消息始终使用扬声器播放，不切换到听筒"));

        // 群管理与互动
        ALL.add(new Feature("群聊与互动", "group_title", "群头衔", "你是群主时，群员发指令即自动授予对应头衔",
                Feature.P_TEXT, "指令前缀", 0, 0, "我要头衔"));
        ALL.add(new Feature("群聊与互动", "auto_fire", "自动续火", "按时刻自动给指定对象续火",
                Feature.P_NUMBER, "触发时刻", 0, 23, "23"));
        ALL.add(new Feature("群聊与互动", "auto_group_clock", "自动群打卡",
                "每天 00:00 使用 QQ 原生群打卡；未完成时启动 QQ 自动补签"));
        ALL.add(new Feature("群聊与互动", "fake_group_owner", "假群主",
                "发送群消息时附加群主头衔字段，管理员无效，是否展示由 QQ 服务端决定（需重启QQ）"));
        ALL.add(new Feature("群聊与互动", "file_download_count", "文件下载次数", "群文件显示具体下载次数"));
        ALL.add(new Feature("群聊与互动", "exact_msg_count", "显示具体消息数量",
                "主页聊天列表显示真实未读数量，不再显示 99+"));
        ALL.add(new Feature("群聊与互动", "remove_forward_limit", "移除转发数量限制",
                "解除转发联系人时最多选择 9 人的限制"));
        ALL.add(new Feature("群聊与互动", "auto_rename_apk", "上传 APK 时重命名",
                "上传时自动命名为：应用名称_版本号.APK"));
        ALL.add(new Feature("联系人管理", "friend_multi_delete", "好友多选删除",
                "点击打开好友列表，可搜索、全选并按队列批量删除"));

        // 界面与精简
        ALL.add(new Feature("界面精简", "hide_qqshow", "屏蔽 QQ 秀",
                "屏蔽 QQ 秀头像与相关 DIY 入口，不影响个性名片（需重启QQ）"));
        ALL.add(new Feature("界面精简", "hide_sys_time", "隐藏系统时间",
                "聊天界面居中显示的时间戳不显示（需重启QQ）"));
        ALL.add(new Feature("界面精简", "bubble_redirect", "气泡重定向",
                "按分享链接中的 Item ID 重定向气泡（需重启QQ，Android 可见）"));
        ALL.add(new Feature("界面精简", "disable_home_pull_down", "禁止首页下拉小程序",
                "保留短距离下拉刷新，禁止长距离下拉呼出小程序面板（需重启QQ）"));
        ALL.add(new Feature("界面精简", "apk1_as_apk", "APK.1 识别为安装包",
                "将 .apk.1 和 .apk (1).1 文件按安装包识别（需重启QQ）"));
        ALL.add(new Feature("开发工具", "inject_vconsole", "网页 VConsole",
                "在 QQ 网页右下角注入调试按钮，可查看 URL、Console、网络与页面结构（需重启QQ）"));
        ALL.add(new Feature("开发工具", "compat_center", "兼容性与安全",
                "查看 Hook 状态、QQ 版本指纹并管理安全模式"));

        // 隐私与伪装
        ALL.add(new Feature("隐私与限制", "flash_photo", "闪照破解", "闪照直接按图片显示并可保存"));
        ALL.add(new Feature("隐私与限制", "unblock_risk_url", "解除风险拦截",
                "点击消息中的链接时不再跳转风险拦截页（需重启QQ）"));
        ALL.add(new Feature("隐私与限制", "skip_scan", "解除扫码限制",
                "跳过扫码确认等待，并解除长按识别与相册扫码风险检查（需重启QQ）"));
        ALL.add(new Feature("隐私与限制", "anonymize", "匿名化",
                "对聊天中的头像和群昵称直接打马赛克"));
    }

    public static Feature byId(String id) {
        for (Feature f : ALL) {
            if (f.id.equals(id)) return f;
        }
        return null;
    }

    private Features() {
    }
}
