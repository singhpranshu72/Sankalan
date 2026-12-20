/* Shared behaviour for the sign-in and sign-up pages. */
const Auth = (() => {
    const ICON_ALERT = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><path d="M12 8v4M12 16h.01"/></svg>';

    /**
     * Wires the Student/Admin switch. onChange(role) runs on every change (including the first).
     * Returns a getter for the current role.
     */
    function initRoleSwitch(onChange) {
        const sw = document.querySelector('.role-switch');
        const buttons = sw.querySelectorAll('button[data-role]');
        let role = (App.param('role') || '').toUpperCase() === 'ADMIN' ? 'ADMIN' : 'STUDENT';

        function set(r, focus) {
            role = r;
            sw.dataset.role = r;
            buttons.forEach((b) => {
                const on = b.dataset.role === r;
                b.setAttribute('aria-selected', on);
                b.tabIndex = on ? 0 : -1;
                if (on && focus) b.focus();
            });
            document.body.classList.toggle('admin-mode', r === 'ADMIN');
            hideError();
            const url = new URL(location.href);
            if (r === 'ADMIN') url.searchParams.set('role', 'admin'); else url.searchParams.delete('role');
            history.replaceState(null, '', url);
            onChange(r);
        }
        buttons.forEach((b) => b.addEventListener('click', () => set(b.dataset.role)));
        // Arrow keys move between the two tabs.
        sw.addEventListener('keydown', (e) => {
            if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
                e.preventDefault();
                set(role === 'ADMIN' ? 'STUDENT' : 'ADMIN', true);
            }
        });
        set(role);
        return () => role;
    }

    /** Show/hide buttons and Caps Lock hints for every password field. */
    function initPasswordFields() {
        document.querySelectorAll('.pw-toggle').forEach((btn) => {
            const input = document.getElementById(btn.dataset.for);
            btn.addEventListener('click', () => {
                const show = input.type === 'password';
                input.type = show ? 'text' : 'password';
                btn.setAttribute('aria-pressed', show);
                btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
                input.focus();
            });
        });
        document.querySelectorAll('input[data-caps]').forEach((input) => {
            const hint = document.getElementById(input.dataset.caps);
            const check = (e) => {
                if (!e.getModifierState) return;
                const on = e.getModifierState('CapsLock');
                if (on) { hint.textContent = 'Caps Lock is on.'; hint.classList.add('warn'); }
                else if (hint.classList.contains('warn')) { hint.textContent = ''; hint.classList.remove('warn'); }
            };
            input.addEventListener('keydown', check);
            input.addEventListener('keyup', check);
            input.addEventListener('blur', () => {
                if (hint.classList.contains('warn')) { hint.textContent = ''; hint.classList.remove('warn'); }
            });
        });
    }

    const card = () => document.querySelector('.auth-card');
    const errorEl = () => document.getElementById('error');

    function showError(msg) {
        const el = errorEl();
        el.innerHTML = ICON_ALERT + '<span></span>';
        el.lastChild.textContent = msg;
        el.classList.remove('hidden');
        const c = card();
        c.classList.remove('shake');
        void c.offsetWidth; // restart the animation
        c.classList.add('shake');
    }
    function hideError() { errorEl().classList.add('hidden'); }

    /** Mark a field valid / invalid / neutral (null) with an optional hint. */
    function setField(input, state, hint) {
        const group = input.closest('.f-group');
        group.classList.toggle('valid', state === true);
        group.classList.toggle('invalid', state === false);
        input.setAttribute('aria-invalid', state === false);
        const h = group.querySelector('.f-hint');
        if (h && hint !== undefined && !h.classList.contains('warn')) h.textContent = hint;
    }

    /** Runs fn with the submit button in its loading state; shows success before redirecting. */
    async function submit(btn, labels, fn) {
        const text = btn.querySelector('.label');
        btn.disabled = true;
        btn.classList.add('loading');
        text.textContent = labels.loading;
        try {
            await fn();
            btn.classList.remove('loading');
            btn.classList.add('success');
            text.textContent = labels.success;
            setTimeout(() => { location.href = '/'; }, 450);
        } catch (err) {
            btn.disabled = false;
            btn.classList.remove('loading');
            text.textContent = labels.idle;
            showError(err.message || 'Something went wrong. Try again.');
        }
    }

    // Already signed in? Go straight home. (Also issues the CSRF cookie.)
    App.currentUser().then((u) => u && (location.href = '/'));
    document.addEventListener('animationend', (e) => {
        if (e.target.classList && e.target.classList.contains('shake')) e.target.classList.remove('shake');
    });

    return { initRoleSwitch, initPasswordFields, showError, hideError, setField, submit };
})();
