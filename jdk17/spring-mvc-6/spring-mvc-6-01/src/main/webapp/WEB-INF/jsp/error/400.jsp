<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>400 · 请求无法处理</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/static/css/error.css">
</head>
<body>
    <main class="error-page" aria-labelledby="error-title">
        <section class="error-box">
            <p class="error-eyebrow">请求异常</p>
            <p class="error-status" aria-label="HTTP 状态码 400">
                <span class="error-code">400</span>
                <span class="error-type" aria-hidden="true">Bad Request</span>
            </p>
            <h1 id="error-title">请求无法处理</h1>
            <p class="error-description">这次请求的格式或参数有误，服务器暂时无法处理。</p>
            <div class="error-hint">
                <h2>检查请求内容</h2>
                <p>确认访问地址无误，并补全表单中的必填内容后重新提交。</p>
            </div>
            <a class="error-home" href="${pageContext.request.contextPath}/">
                <span aria-hidden="true">←</span>
                返回首页
            </a>
        </section>
        <p class="error-footer">球场预约系统</p>
    </main>
</body>
</html>
