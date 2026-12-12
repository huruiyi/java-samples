const result = document.getElementById('result');
const status = document.getElementById('status');

async function call(api, options = {}, onResponse) {
    status.textContent = '正在请求…';
    try {
        const response = await fetch(new URL(api, document.baseURI), options);
        if (onResponse) onResponse(response);
        const text = await response.text();
        let content = text;
        let data;
        try {
            data = JSON.parse(text);
            content = JSON.stringify(data, null, 2);
        } catch (_) {
        }
        status.textContent = 'HTTP ' + response.status;
        result.textContent = (options.method || 'GET') + ' ' + api + '\nX-Request-Id: ' + (response.headers.get('X-Request-Id') || '无') + '\n\n' + content;
        result.scrollTop = 0;
        return data;
    } catch (error) {
        if (status.textContent === '正在请求…') {
            status.textContent = '请求失败';
            result.textContent = error.message;
        }
    }
}

document.querySelectorAll('[data-api]').forEach(button => button.addEventListener('click', () => call(button.dataset.api, {
    method: button.dataset.method || 'GET', headers: button.dataset.token ? {'X-Demo-Token': 'demo-token'} : {}
})));
document.getElementById('echo-form').addEventListener('submit', event => {
    event.preventDefault();
    call('app/demo/echo', {method: 'POST', body: new URLSearchParams(new FormData(event.currentTarget))});
});
document.getElementById('upload-form').addEventListener('submit', event => {
    event.preventDefault();
    call('app/demo/upload', {method: 'POST', body: new FormData(event.currentTarget)});
});
// 数据库写操作禁用表单按钮，避免同一次操作被重复提交。
// Disable form buttons during database writes to prevent duplicate submissions.
const contactForm = document.getElementById('contact-form');
const contactId = document.getElementById('contact-id');
const contactMessage = document.getElementById('contact-message');

function selectedContactId() {
    if (!/^[1-9]\d*$/.test(contactId.value)) {
        contactMessage.textContent = '请先填写有效的联系人 ID。';
        contactId.focus();
        return null;
    }
    return contactId.value;
}

async function contactRequest(action) {
    const id = ['update', 'find', 'delete'].includes(action) ? selectedContactId() : null;
    if (['update', 'find', 'delete'].includes(action) && !id) return;
    const buttons = contactForm.querySelectorAll('button');
    buttons.forEach(button => button.disabled = true);
    contactMessage.textContent = '正在操作数据库…';
    try {
        let api = 'app/demo/contacts';
        let options = {};
        if (id) api += '/' + encodeURIComponent(id);
        if (action === 'rollback') api += '/rollback';
        if (['create', 'update', 'rollback'].includes(action)) {
            options = {
                method: action === 'update' ? 'PUT' : 'POST', headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({name: document.getElementById('contact-name').value, email: document.getElementById('contact-email').value})
            };
        } else if (action === 'delete') {
            options.method = 'DELETE';
        }
        let operationOk = false;
        const data = await call(api, options, response => {
            operationOk = response.ok;
        });
        if (operationOk && data) {
            if (data.id && !data.deleted) {
                contactId.value = data.id;
                document.getElementById('contact-name').value = data.name;
                document.getElementById('contact-email').value = data.email;
            }
            if (data.deleted) contactId.value = '';
            contactMessage.textContent = data.deleted ? '联系人已删除。' : '操作成功，结果已显示在右侧。';
        } else {
            contactMessage.textContent = data?.error || '操作失败，请查看右侧响应。';
        }
    } finally {
        buttons.forEach(button => button.disabled = false);
    }
}

contactForm.addEventListener('submit', event => {
    event.preventDefault();
    contactRequest(event.submitter.value);
});
document.getElementById('contact-find').addEventListener('click', () => contactRequest('find'));
document.getElementById('contact-delete').addEventListener('click', () => contactRequest('delete'));
call('app/demo/application').then(data => {
    if (data && data.uploadLimits) {
        const limits = data.uploadLimits;
        document.getElementById('limits').textContent = '单文件 ' + limits.maxFileBytes / 1048576 + ' MB，整次请求 ' + limits.maxRequestBytes / 1048576 + ' MB，' + limits.fileThresholdBytes / 1024 + ' KB 后转存临时文件。超过限制由服务端返回 413。';
    }
});
