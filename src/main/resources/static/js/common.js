/* Shared helpers: API calls (with CSRF), auth, nav bar, small UI utilities. */
const App = (() => {
    function cookie(name) {
        const m = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
        return m ? decodeURIComponent(m[1]) : null;
    }

    /** JSON fetch wrapper. Throws Error(message) on non-2xx; redirects to login on 401 (except auth calls). */
    async function api(url, { method = 'GET', body } = {}) {
        const headers = { Accept: 'application/json' };
        if (body !== undefined) headers['Content-Type'] = 'application/json';
        if (method !== 'GET') {
            const token = cookie('XSRF-TOKEN');
            if (token) headers['X-XSRF-TOKEN'] = token;
        }
        const res = await fetch(url, {
            method, headers, credentials: 'same-origin',
            body: body !== undefined ? JSON.stringify(body) : undefined,
        });
        if (res.status === 401 && !url.startsWith('/api/auth/')) {
            location.href = '/login.html';
            throw new Error('Session expired, please sign in again');
        }
        const text = await res.text();
        let data = null;
        if (text) {
            try { data = JSON.parse(text); } catch { data = text; }
        }
        if (!res.ok) {
            const msg = (data && data.error) || (res.status === 403 ? 'Not allowed (try reloading the page)' : `Request failed (${res.status})`);
            throw new Error(msg);
        }
        return data;
    }

    async function currentUser() {
        try { return await api('/api/auth/me'); } catch { return null; }
    }

    /** Ensures someone is signed in (else redirects), renders the nav bar and returns the user. */
    async function requireUser(active) {
        const user = await currentUser();
        if (!user) {
            location.href = '/login.html';
            return new Promise(() => {});
        }
        renderNav(user, active);
        return user;
    }

    function renderNav(user, active) {
        const nav = document.getElementById('nav');
        if (!nav) return;
        const link = (href, key, label) => `<a href="${href}" class="${active === key ? 'active' : ''}">${label}</a>`;
        nav.className = 'nav';
        nav.innerHTML = `
            <a class="brand" href="/"><span class="logo">&lt;/&gt;</span> Sankalan</a>
            <div class="links">
                ${link('/', 'home', 'Home')}
                ${link('/subjects.html?type=mcq', 'mcq', 'MCQ')}
                ${link('/subjects.html?type=coding', 'coding', 'Coding')}
            </div>
            <div class="user">
                <span class="name">${esc(user.fullName)}</span>
                <span class="badge ${user.role}">${user.role === 'ADMIN' ? 'Admin' : 'Student'}</span>
                <button class="btn small" id="logout-btn">Logout</button>
            </div>`;
        document.getElementById('logout-btn').addEventListener('click', async () => {
            try { await api('/api/auth/logout', { method: 'POST' }); } catch { /* ignore */ }
            location.href = '/login.html';
        });
    }

    function esc(s) {
        return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
    }

    function param(name) {
        return new URLSearchParams(location.search).get(name);
    }

    let toastTimer;
    function toast(message, type = '') {
        let el = document.getElementById('toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'toast';
            document.body.appendChild(el);
        }
        el.textContent = message;
        el.className = 'show ' + type;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => (el.className = ''), 3000);
    }

    function fmtDuration(sec) {
        sec = Math.max(0, Math.floor(sec));
        const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
        const pad = (n) => String(n).padStart(2, '0');
        return h ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`;
    }

    function fmtDate(iso) {
        return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
    }

    /** Opens a modal with the given inner HTML; returns {el, close}. Clicking the backdrop or Esc closes it. */
    function modal(html, { wide = false } = {}) {
        const backdrop = document.createElement('div');
        backdrop.className = 'modal-backdrop';
        backdrop.innerHTML = `<div class="modal ${wide ? 'wide' : ''}">${html}</div>`;
        document.body.appendChild(backdrop);
        const close = () => {
            backdrop.remove();
            document.removeEventListener('keydown', onKey);
        };
        const onKey = (e) => e.key === 'Escape' && close();
        document.addEventListener('keydown', onKey);
        backdrop.addEventListener('mousedown', (e) => e.target === backdrop && close());
        backdrop.querySelectorAll('[data-close]').forEach((b) => b.addEventListener('click', close));
        return { el: backdrop.querySelector('.modal'), close };
    }

    function initials(name) {
        return name.split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('');
    }

    const COLORS = ['#2563eb', '#7c3aed', '#db2777', '#ea580c', '#16a34a', '#0891b2', '#4f46e5', '#ca8a04'];
    function colorFor(id) {
        return COLORS[Number(id) % COLORS.length];
    }

    return { api, currentUser, requireUser, esc, param, toast, fmtDuration, fmtDate, modal, initials, colorFor };
})();
