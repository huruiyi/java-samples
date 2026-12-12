(() => {
    const form = document.getElementById('upload-form');
    const input = document.getElementById('file');
    const zone = document.getElementById('drop-zone');
    const error = document.getElementById('client-error');
    const status = document.getElementById('upload-status');
    const maxSize = Number(form.dataset.maxFileSize);
    const maxFileLabel = form.dataset.maxFileLabel;

    function showError(message) {
        error.textContent = message;
        error.hidden = !message;
    }

    function refresh() {
        const file = input.files[0];
        showError('');
        document.getElementById('selected-file').hidden = !file;
        if (file) {
            document.getElementById('file-name').textContent = file.name;
            document.getElementById('file-size').textContent = (file.size / 1024 / 1024).toFixed(2) + ' MB · 待上传';
            status.textContent = '已选择 1 个文件';
            if (file.size > maxSize) showError('文件超过 ' + maxFileLabel + '，请选择较小的文件。');
            else if (!file.size) showError('文件内容为空，请重新选择。');
        } else status.textContent = '选择文件后，即可开始上传';
    }

    input.addEventListener('change', refresh);
    document.getElementById('remove-file').addEventListener('click', () => {
        input.value = '';
        refresh();
        input.focus();
    });
    ['dragenter', 'dragover'].forEach(type => zone.addEventListener(type, event => {
        event.preventDefault();
        zone.classList.add('is-dragging');
    }));
    ['dragleave', 'drop'].forEach(type => zone.addEventListener(type, event => {
        event.preventDefault();
        zone.classList.remove('is-dragging');
    }));
    zone.addEventListener('drop', event => {
        const files = event.dataTransfer.files;
        if (files.length !== 1) {
            showError('每次请选择 1 个文件。');
            return;
        }
        input.files = files;
        refresh();
    });
    form.addEventListener('submit', event => {
        const file = input.files[0];
        if (!file || !file.size || file.size > maxSize) {
            event.preventDefault();
            showError(!file ? '请先选择要上传的文件。' : !file.size ? '文件内容为空，请重新选择。' : '文件超过 ' + maxFileLabel + '，请选择较小的文件。');
            return;
        }
        document.getElementById('submit-button').disabled = true;
        document.getElementById('submit-label').textContent = '正在上传…';
        status.textContent = '正在发送文件，请保持页面打开';
        form.setAttribute('aria-busy', 'true');
    });
    window.addEventListener('pageshow', () => {
        document.getElementById('submit-button').disabled = false;
        document.getElementById('submit-label').textContent = '开始上传';
        form.removeAttribute('aria-busy');
        refresh();
    });
})();
