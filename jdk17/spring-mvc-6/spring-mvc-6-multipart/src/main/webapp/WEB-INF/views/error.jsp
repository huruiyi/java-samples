<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>上传未完成 · 文件工作台</title>
    <link rel="stylesheet" href="<c:url value='/resources/css/upload.css'/>">
</head>
<body>
<%@ include file="partials/header.jspf" %>
<main class="workspace">
    <section class="panel result-panel">
        <div class="result-icon error" aria-hidden="true">!</div>
        <span class="overline">UPLOAD INCOMPLETE</span>
        <h1>这次上传未能完成</h1>
        <p>检查文件后，再试一次。</p>
        <div class="notice notice-error" role="alert"><c:choose><c:when test="${not empty errors}"><c:out
                value="${errors}"/></c:when><c:otherwise>文件未能保存，请重新选择文件后上传。</c:otherwise></c:choose></div>
        <div class="result-actions">
            <a class="button button-primary" href="<c:url value='/'/>">返回上传页面</a>
        </div>
        <p class="result-caption">每次上传 1 个文件，最大 ${uploadLimits.maxFileSizeDisplay}。</p></section>
</main>
</body>
</html>
