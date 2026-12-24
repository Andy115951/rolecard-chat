# 罗卡官网

[English](README.md) | 简体中文

静态站的 `/` 为简体中文版，`/en/` 为英文版。五屏画廊和 Mac 窗口都截自实际运行的应用。阅读排版和世界书试跑在浏览器内使用虚构文字和简单的关键词匹配，不会请求模型。

## 构建与检查

在本目录使用 Node.js 22 或更新版本，无需安装依赖。

```sh
node --test test.mjs
node build.mjs
python3 -m http.server 4190 --bind 127.0.0.1 --directory dist
```

离线构建链接到 `main` 上已成功的 **Verify previews** 记录。部署前请用已登录的 GitHub CLI 构建到新的空目录。脚本读取公开构建信息，检查两端测试文件的名称、大小和过期时间。网页指向对应构建并显示 ZIP 名称。任意一个 ZIP 过期后，启用脚本的页面会自动切换到成功构建列表。两张卡片下方始终保留列表入口。

```sh
out="$(mktemp -d)"
node build.mjs "$out" --with-builds
```

请在手机和桌面宽度下检查中英文深浅两种外观，验证画廊、键盘导航、阅读设置、世界书命中结果及两个 GitHub 入口。只把已核验的输出目录部署到原来的 VibeDrop 站点，保持仅通过链接访问。部署记录、登录信息和站点标识保留在 Git 之外。[VibeDrop CLI 指南](https://vibedrop.cc/skill.md)

```sh
vibedrop deploy "$out" --slug "${VIBEDROP_SLUG:?Set the existing site slug}" --unlisted --title "罗卡 · RoleCard Tavern"
```

## 下载入口与素材

[build.mjs](build.mjs) 中的两个 `release` 配置默认都是 `null`。下载测试构建需登录 GitHub，文件保留 14 天。将来公开发布安装包后，可按平台填写 `version`、`tag`、`published`（UTC 日期）、`url` 和 `sha256`。脚本会通过 GitHub CLI 验证公开发布记录和校验值，再展示安装包链接。构建官网不会签名或发布应用安装包。

启动图标来自 Android 应用。[截图目录](public/assets/screens) 中的 24 张 WebP 展示虚构的「雾港」会话、角色与设置，涵盖中英文和日夜两种外观。替换截图时请使用隔离的虚构资料，去掉元数据并逐张确认没有私人信息再提交。

两张原创 ImageGen 全景图以版画线条和水彩天空描绘同一座港口的晨光与灯火，画面包括灯塔与帆船。迁移区沿用此前的原创角色卡插画。构建到空目录时只会复制 [build.mjs](build.mjs) 中选定的资源。
