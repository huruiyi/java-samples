<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>上传成功 · 文件工作台</title>
    <link rel="stylesheet" href="<c:url value='/resources/css/upload.css'/>">
</head>
<body>
<%@ include file="partials/header.jspf" %>
<main class="workspace">
    <section class="panel result-panel">
        <div class="result-icon" aria-hidden="true">✓</div>
        <span class="overline">UPLOAD COMPLETE</span>
        <h1>文件上传成功</h1>
        <p>文件已保存，可以打开查看或下载。</p>
        <div class="selected-file result-file">
            <span class="file-symbol" aria-hidden="true">↥</span>
            <div class="file-details">
                <strong><c:out value="${filename}"/></strong>
                <span>上传完成</span>
            </div>
        </div>
        <div class="result-actions">
            <a class="button button-primary" href="<c:out value='${fileUrl}'/>" download>下载文件 ↓</a>
            <a class="button button-secondary" href="<c:url value='/'/>">继续上传</a>
        </div>
    </section>
</main>
</body>
</html>
