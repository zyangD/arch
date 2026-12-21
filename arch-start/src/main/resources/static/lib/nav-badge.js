/**
 * 侧边栏“审批中心”未读消息徽标
 * <p>读取当前登录用户在消息中心的待办类（TYPE=TODO）未读消息数，渲染到 #nav-pending-count。
 * 同时暴露 NC_markTodoRead(bizId) 供“查看待审批事项”时清除对应业务未读（徽标 -1）。</p>
 */
(function () {
    var BASE = '/ncyz';

    // 注入徽标样式（单一来源，避免每页重复写 <style>）
    var css = ''
        + '.nc-nav a{position:relative;}'
        // 徽标相对菜单项垂直居中：top 50% 再用 translateY(-50%) 回拉自身高度的一半（旧版为贴顶定位，已改为居中）
        + '.nc-nav-badge{position:absolute;top:50%;transform:translateY(-50%);right:6px;min-width:18px;height:18px;line-height:18px;'
        + 'padding:0 5px;background:#e0524b;color:#fff;font-size:11px;font-weight:700;border-radius:9px;'
        + 'text-align:center;box-shadow:0 0 0 2px var(--c-side,#3c2417);font-family:inherit;}'
        + '.nc-nav-badge.nc-nav-badge--zero{display:none !important;}';
    var style = document.createElement('style');
    style.type = 'text/css';
    style.appendChild(document.createTextNode(css));
    document.head.appendChild(style);

    function el() {
        return document.getElementById('nav-pending-count');
    }

    function render(count) {
        var node = el();
        if (!node) { return; }
        count = (typeof count === 'number' && count > 0) ? count : 0;
        if (count <= 0) {
            node.textContent = '';
            node.className = 'nc-nav-badge nc-nav-badge--zero';
            node.style.display = 'none';
            return;
        }
        node.textContent = count > 99 ? '99+' : String(count);
        node.className = 'nc-nav-badge';
        node.style.display = '';
    }

    function refreshNavUnread() {
        if (!el()) { return; }
        fetch(BASE + '/message/unreadCount?type=TODO', { credentials: 'include' })
            .then(function (r) { return r.json(); })
            .then(function (res) {
                var c = (res && (typeof res.data === 'number')) ? res.data : 0;
                render(c);
            })
            .catch(function () { /* 忽略：侧边栏徽标刷新失败不影响主流程 */ });
    }

    // 当前用户查看某业务的待审批事项后，清除其未读（徽标 -1）
    function markTodoRead(bizId) {
        if (!bizId) { return; }
        fetch(BASE + '/message/markReadByBiz?bizId=' + encodeURIComponent(bizId), {
            method: 'POST', credentials: 'include'
        }).then(refreshNavUnread).catch(function () {});
    }

    window.NC_refreshNavUnread = refreshNavUnread;
    window.NC_markTodoRead = markTodoRead;

    // AI 工作台仅对领队(role=1)开放：入口默认 display:none，仅领队显示
    function applyAiWorkbenchVisibility() {
        var ai = document.getElementById('nav-ai');
        if (!ai) { return; }
        try {
            if (localStorage.getItem('nanchenCurrentRole') === '1') {
                ai.style.display = '';
            }
        } catch (e) { /* localStorage 不可用时保持隐藏 */ }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', applyAiWorkbenchVisibility);
    } else {
        applyAiWorkbenchVisibility();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', refreshNavUnread);
    } else {
        refreshNavUnread();
    }
    // 轻量轮询，保证跨页面不刷新也能保持徽标最新
    setInterval(refreshNavUnread, 45000);
})();
