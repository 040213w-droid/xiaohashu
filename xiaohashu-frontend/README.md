# 小哈书前端

使用 Vue 3、Vite、Pinia 和 Tailwind CSS。页面包含发现、搜索、个人主页和关注关系等，路由定义在 [src/router](src/router/)，接口封装位于 [src/api](src/api/)。

## 本地开发

安装 Node.js 20+，在本目录执行：

```sh
npm ci
npm run dev
```

浏览器打开 http://127.0.0.1:5173 。[vite.config.js](vite.config.js) 会把 `/api` 请求转发到 `http://127.0.0.1:8000` 并移除前缀。需要登录或请求真实数据时，请先按[后端运行说明](../README-local.md)启动服务。根目录的一键启动脚本已启动前端时，无需重复执行 `npm run dev`。

## 构建

```sh
npm run build
npm run preview
```

构建结果位于 `dist/`。部署到静态服务器时，需要单独配置 API 反向代理和前端路由回退。
