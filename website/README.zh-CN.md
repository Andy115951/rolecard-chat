# 罗卡官网

[English](README.md) | 简体中文

官网介绍 Android 和 Apple 芯片 Mac 的开发预览版。首页使用简体中文，英文版路径为 `/en/`。页面在浏览器本地展示虚构对话示例。公开安装包的入口指向 GitHub Releases。

在此目录使用 Node.js 22 或更新版本构建静态文件。

```sh
node build.mjs
python3 -m http.server 4190 --bind 127.0.0.1 --directory dist
```

将 `dist/` 部署到 VibeDrop。构建只复制网站资源。更新时用 `--slug` 指定已有站点标识即可保留网址。账号凭据和部署记录请保存在 Git 跟踪范围之外。[VibeDrop 命令行指南](https://vibedrop.cc/skill.md)

```sh
vibedrop deploy ./dist --unlisted --title "罗卡 · RoleCard Tavern"
```

网站图标由应用的 Android 启动图标渲染。首屏使用内置 ImageGen 生成原创插画，描绘午夜雨巷里一座木石酒馆。提示词指定拱窗与半开的门透出琥珀色灯光、深梅色阴影、湿润石板路和写实插画风格，画面不含文字或可识别的既有设计。[优化后的网站插画](public/assets/tavern-night.webp)

功能演示沿用同一段虚构的灯塔故事。路线图以 HTML 预览和原创 ImageGen 插画展示五项规划中的界面。五个提示词分别描绘灯下书册、原创角色卡、带标签的旅行日志、航海图上的铜制放大镜和上锁的档案箱。成品 WebP 位于 [public/assets](public/assets)。阅读设置和世界书试跑只在浏览器中使用虚构文本及预设示例结果。
