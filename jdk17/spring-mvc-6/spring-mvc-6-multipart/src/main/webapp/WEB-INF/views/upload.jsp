<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>上传文件 · 文件工作台</title>
    <link rel="stylesheet" href="<c:url value='/resources/css/upload.css'/>">
    <script defer src="<c:url value='/resources/js/upload.js'/>"></script>
</head>
<body>
<%@ include file="partials/header.jspf" %>
<main class="workspace">
    <div class="eyebrow">文件工作台
        <span>/</span>
        上传文件
    </div>
    <section class="page-heading">
        <span class="overline">FILE UPLOAD</span>
        <h1>文件上传，轻松完成。</h1>
        <p>选择一个文件，上传后即可查看或下载。</p></section>
    <div class="upload-layout">
        <section class="panel" aria-labelledby="upload-title">
            <div class="panel-heading">
                <div><h2 id="upload-title">上传文件</h2>
                    <p>从本地选择，或直接拖拽到下方</p></div>
                <span class="step-label">01 / 选择文件</span>
            </div>
            <form id="upload-form" data-max-file-size="${uploadLimits.maxFileSizeBytes}"
                  data-max-file-label="${uploadLimits.maxFileSizeDisplay}" method="post"
                  action="<c:url value='/upload'/>" enctype="multipart/form-data">
                <div id="drop-zone" class="drop-zone">
                    <div class="upload-icon" aria-hidden="true">
                        <svg viewBox="0 0 32 32" fill="none">
                            <path d="M16 21V6m-6 6 6-6 6 6M6 21v5h20v-5" stroke="currentColor" stroke-width="2"
                                  stroke-linecap="round" stroke-linejoin="round"/>
                        </svg>
                    </div>
                    <h3>将文件拖到这里</h3>
                    <p>或点击下方按钮，从设备中选择</p>
                    <label class="button button-secondary file-picker">选择文件
                        <input id="file" name="file" type="file" required aria-label="选择要上传的文件"
                               aria-describedby="file-hint client-error">
                    </label>
                    <span class="drop-hint"
                          id="file-hint">每次上传 1 个文件 · 最大 ${uploadLimits.maxFileSizeDisplay}</span>
                </div>
                <div class="selected-file" id="selected-file" hidden>
                    <span class="file-symbol" aria-hidden="true">↥</span>
                    <div class="file-details">
                        <strong id="file-name"></strong>
                        <span id="file-size"></span>
                    </div>
                    <button type="button" id="remove-file" class="text-button">移除</button>
                </div>
                <p class="notice notice-error" id="client-error" role="alert" hidden></p><c:if
                    test="${not empty error}"><p class="notice notice-error" role="alert"><c:out value="${error}"/></p>
            </c:if>
                <div class="form-footer">
                    <span id="upload-status" role="status">选择文件后，即可开始上传</span>
                    <button id="submit-button" class="button button-primary" type="submit">
                        <span id="submit-label">开始上传</span>
                        <span aria-hidden="true">↑</span>
                    </button>
                </div>
            </form>
        </section>
        <aside class="guide">
            <span class="guide-icon" aria-hidden="true">i</span>
            <h2>上传小贴士</h2>
            <div class="guide-item">
                <span>01</span>
                <div><h3>准备好文件</h3>
                    <p>支持任意文件格式，单个文件不超过 ${uploadLimits.maxFileSizeDisplay}。</p></div>
            </div>
            <div class="guide-item">
                <span>02</span>
                <div><h3>确认后上传</h3>
                    <p>检查文件名称和大小，点击「开始上传」。</p></div>
            </div>
            <div class="guide-item">
                <span>03</span>
                <div><h3>查看上传结果</h3>
                    <p>上传成功后，可打开文件链接，查看或保存文件。</p></div>
            </div>
            <div class="guide-note">上传过程中，请保持页面打开。</div>
        </aside>
    </div>
    <footer class="page-footer">简单、有序地管理每一次上传。
        <span>单文件上传</span>
    </footer>
</main>
</body>
</html>
