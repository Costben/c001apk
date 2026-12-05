<div align="center">

<img src="docs/media/banner.svg" alt="c001apk — 让酷安，轻一点。" width="100%">

# c001apk

**轻量、简体中文的非官方酷安客户端**

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-607D8B?style=flat-square)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](docs/DEVELOPMENT.md)
[![Jetpack Compose](https://img.shields.io/badge/-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](docs/DEVELOPMENT.md)
[![Build](https://github.com/Costben/c001apk/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/Costben/c001apk/actions/workflows/build.yml)
![Platforms](https://img.shields.io/badge/平台-Android-486B78?style=flat-square)
![Status](https://img.shields.io/badge/状态-持续维护中-6E8B74?style=flat-square)
[![Telegram](https://img.shields.io/badge/Telegram-Group-26A5E4?style=flat-square&logo=telegram&logoColor=white)](https://t.me/coui_unofficial)

[下载](https://github.com/Costben/c001apk/releases) · [反馈问题](https://github.com/Costben/c001apk/issues) · [参与开发](docs/DEVELOPMENT.md)

</div>

## 关于

Fork 自 [c001apk-flutter](https://github.com/bggRGjQaUbCoE/c001apk-flutter) 的 Compose 分支，并在其基础上继续维护：修复 API、完善中文体验，让日常浏览保持轻巧。客户端使用 Kotlin / Jetpack Compose，界面采用 [coui17](https://github.com/Costben/coui17) ColorOS 风格组件库。

<table align="center">
  <thead>
    <tr>
      <th align="center">浏览内容</th>
      <th align="center">找到兴趣</th>
      <th align="center">按你的习惯</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center">动态、文章、评论、用户空间</td>
      <td align="center">动态、应用、用户、话题与内容搜索</td>
      <td align="center">明暗主题、字体大小</td>
    </tr>
    <tr>
      <td align="center">图文详情与图片查看</td>
      <td align="center">应用、话题及产品详情</td>
      <td align="center">本地收藏与屏蔽、浏览历史</td>
    </tr>
    <tr>
      <td align="center">Markdown 正文、代码与表格</td>
      <td align="center">更新说明按 Markdown 排版</td>
      <td align="center">保存为 Markdown / 离线 HTML</td>
    </tr>
  </tbody>
</table>

## 界面预览（2026-11-25，Android 2.1.22-pre）

<p align="center">
  <img src="docs/media/screenshots/android-home-2.1.22-pre.avif" width="44%" alt="Android 首页：分类标签、动态信息流与悬浮毛玻璃底栏">
  <img src="docs/media/screenshots/android-detail-2.1.22-pre.avif" width="44%" alt="Android 动态详情：九宫格壁纸、内容保存与回复区">
</p>
<p align="center"><sub>Android · 首页 / 动态详情</sub></p>

<p align="center">
  <img src="docs/media/screenshots/android-search-2.1.22-pre.avif" width="44%" alt="Android 搜索：原位搜索栏、带图标分类标签与搜索结果">
  <img src="docs/media/screenshots/android-settings-2.1.22-pre.avif" width="44%" alt="Android 设置：使用教程、主题、内容过滤与字体大小滑杆">
</p>
<p align="center"><sub>Android · 搜索与筛选 / 设置</sub></p>

## 下载安装

正式安装包可从 [Releases](https://github.com/Costben/c001apk/releases) 获取，也可以参照 [开发指南](docs/DEVELOPMENT.md) 自行构建。

云端构建包可从 [Actions](https://github.com/Costben/c001apk/actions/workflows/build.yml) 的 Artifacts 下载，平台、签名与手动构建方式见 [云端构建指南](docs/CI.md)。

## 开发进度

- [x] 更新公共 API 请求协议、签名与错误处理。
- [x] 完成一轮简体中文汉化。
- [x] 恢复主要游客浏览流程，为部分受限动态、文章提供公开详情回退。
- [x] 基本修复账号登录与状态管理，补齐验证码交互。
- [x] 本地关注与悄悄关注、多账号管理及游客模式切换。
- [x] 主导航与分类设置调整，新增 c001apk 自身更新检测。
- [x] 修复评论完成验证后仍无法加载，更新检测改为每次冷启动检查一次。
- [ ] 继续完善验证码放行与部分账号操作。
- [x] 客户端基于 Kotlin / Jetpack Compose 实现，采用 [coui17](https://github.com/Costben/coui17) ColorOS 风格组件库：主导航、信息流、详情与回复、搜索与筛选、用户 / 应用 / 话题 / 酷图、浏览历史与设置均已接通，见 [开发指南](docs/DEVELOPMENT.md)。
- [x] 补齐搜索内容类型与排序筛选、级联三点菜单、浏览历史原位展开、楼主置顶回复与缩略图加载修复。

当前只维护 **Android**。客户端使用 Kotlin / Jetpack Compose，界面使用 coui17，包名为 `app.awavenue.c001apk.coui`，最低支持 Android 6.0（API 23），targetSdk 37。

> [!NOTE]
> 部分内容仍受登录、验证码和服务端接口限制，验证码放行与部分账号操作仍需继续完善。

## 交流与反馈

使用问题、功能建议与版本讨论都可以到 Telegram 讨论群：**https://t.me/coui_unofficial**

## 参与与致谢

欢迎提交 [Issue](https://github.com/Costben/c001apk/issues) 或 Pull Request。反馈请附平台、版本、复现步骤与脱敏错误信息；开发环境、工程目录及检查命令见 [开发指南](docs/DEVELOPMENT.md)。

感谢 [bggRGjQaUbCoE/c001apk-flutter](https://github.com/bggRGjQaUbCoE/c001apk-flutter) 的开源，以及 [daimiaopeng/coolapk-desktop](https://github.com/daimiaopeng/coolapk-desktop) 的协议调研参考；感谢 [KiritoXDone/c001apk](https://github.com/KiritoXDone/c001apk) 在内容过滤、二手与到手价卡片、大屏双栏以及图片加载健壮性等功能设计上的参考。

本项目沿用 [GNU AGPL v3](LICENSE)，第三方来源与 MIT 许可见 [第三方声明](docs/THIRD_PARTY_NOTICES.md)。本项目与酷安官方无隶属关系，酷安名称、商标及服务内容归相应权利人所有。
