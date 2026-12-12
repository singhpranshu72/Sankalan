(async () => {
    const isCoding = (App.param('type') || 'mcq').toLowerCase() === 'coding';
    const TYPE = isCoding ? 'CODING' : 'MCQ';
    const user = await App.requireUser(isCoding ? 'coding' : 'mcq');
    const isAdmin = user.role === 'ADMIN';
    const $ = (id) => document.getElementById(id);
    const word = isCoding ? 'topic' : 'subject';

    document.title = (isCoding ? 'Coding' : 'MCQ') + ' · Sankalan';
    $('hero').classList.toggle('admin-hero', isAdmin);
    $('hero-title').textContent = isCoding ? 'Coding Practice' : 'MCQ Practice';
    $('hero-text').textContent = isAdmin
        ? (isCoding
            ? 'Create topics and add coding problems with sample and hidden test cases.'
            : 'Create subjects and build question banks. You can also preview tests the way students see them.')
        : (isCoding
            ? 'Pick a topic, solve problems in Java, C, C++, Python or JavaScript, and get judged instantly against test cases.'
            : 'Pick a subject and take a timed test. Get instant results with explanations for every question.');
    $('search').placeholder = `Search ${word}s…`;
    if (isAdmin) {
        $('hero-actions').innerHTML = `<button class="btn white" id="new-subject">+ New ${word}</button>`;
        $('new-subject').addEventListener('click', () => openEditor());
    }

    let subjects = [];

    async function load() {
        try {
            subjects = await App.api('/api/subjects?type=' + TYPE);
            render();
        } catch (e) {
            App.toast(e.message, 'error');
        }
    }

    function detailUrl(s) {
        return (isCoding ? '/coding-topic.html?id=' : '/mcq-subject.html?id=') + s.id;
    }

    function progressHtml(s) {
        if (isAdmin) return '';
        if (isCoding) {
            const pct = s.itemCount ? Math.round((s.solved / s.itemCount) * 100) : 0;
            return `<div class="muted" style="font-size:13px">Solved ${s.solved} / ${s.itemCount}</div>
                    <div class="progress"><div style="width:${pct}%"></div></div>`;
        }
        return s.attempts
            ? `<div class="meta"><span class="chip green">Best: ${s.bestScore}/${s.itemCount}</span>
               <span class="chip">${s.attempts} attempt${s.attempts > 1 ? 's' : ''}</span></div>`
            : `<div class="meta"><span class="chip">Not attempted yet</span></div>`;
    }

    function render() {
        const q = $('search').value.trim().toLowerCase();
        const list = subjects.filter((s) => !q || s.name.toLowerCase().includes(q) || (s.description || '').toLowerCase().includes(q));
        $('count').textContent = `${list.length} ${word}${list.length === 1 ? '' : 's'}`;
        $('empty').classList.toggle('hidden', list.length > 0);
        $('empty').textContent = subjects.length
            ? 'No matches.'
            : (isAdmin ? `No ${word}s yet. Click “New ${word}” to create one.` : `No ${word}s have been published yet.`);

        const unit = isCoding ? 'problem' : 'question';
        $('grid').innerHTML = list.map((s) => `
            <article class="subject-card">
                <div class="icon" style="background:${App.colorFor(s.id)}">${App.esc(App.initials(s.name))}</div>
                <h3>${App.esc(s.name)}</h3>
                <p class="desc">${App.esc(s.description || '')}</p>
                <div class="meta"><span class="chip">${s.itemCount} ${unit}${s.itemCount === 1 ? '' : 's'}</span>
                    ${!isCoding ? `<span class="chip">${s.itemCount} min</span>` : ''}</div>
                ${progressHtml(s)}
                <div class="actions">
                    <a class="btn ${isAdmin ? 'admin' : 'primary'}" href="${detailUrl(s)}">
                        ${isAdmin ? 'Manage' : (isCoding ? 'Solve problems' : 'Practise')} →</a>
                    ${isAdmin ? `<button class="btn ghost" data-edit="${s.id}" title="Edit">Edit</button>
                                 <button class="btn danger" data-del="${s.id}" title="Delete">Delete</button>` : ''}
                </div>
            </article>`).join('');

        $('grid').querySelectorAll('[data-edit]').forEach((b) =>
            b.addEventListener('click', () => openEditor(subjects.find((s) => s.id == b.dataset.edit))));
        $('grid').querySelectorAll('[data-del]').forEach((b) =>
            b.addEventListener('click', () => remove(subjects.find((s) => s.id == b.dataset.del))));
    }

    function openEditor(subject) {
        const m = App.modal(`
            <h2>${subject ? 'Edit' : 'New'} ${word}</h2>
            <div class="error-box hidden" id="m-error"></div>
            <label class="field"><span>Name</span><input type="text" id="m-name" maxlength="100"></label>
            <label class="field"><span>Description</span><textarea id="m-desc" rows="3" maxlength="500"></textarea></label>
            <div class="modal-actions">
                <button class="btn ghost" data-close>Cancel</button>
                <button class="btn admin" id="m-save">${subject ? 'Save changes' : 'Create'}</button>
            </div>`);
        const name = m.el.querySelector('#m-name');
        const desc = m.el.querySelector('#m-desc');
        name.value = subject?.name || '';
        desc.value = subject?.description || '';
        name.focus();
        m.el.querySelector('#m-save').addEventListener('click', async () => {
            const err = m.el.querySelector('#m-error');
            try {
                const body = { name: name.value, description: desc.value, type: TYPE };
                if (subject) await App.api('/api/admin/subjects/' + subject.id, { method: 'PUT', body });
                else await App.api('/api/admin/subjects', { method: 'POST', body });
                m.close();
                App.toast(subject ? 'Saved' : `${word[0].toUpperCase() + word.slice(1)} created`);
                load();
            } catch (e) {
                err.textContent = e.message;
                err.classList.remove('hidden');
            }
        });
    }

    async function remove(s) {
        const unit = isCoding ? 'problems and submissions' : 'questions and attempts';
        if (!confirm(`Delete "${s.name}"? All of its ${unit} will be deleted too.`)) return;
        try {
            await App.api('/api/admin/subjects/' + s.id, { method: 'DELETE' });
            App.toast('Deleted');
            load();
        } catch (e) {
            App.toast(e.message, 'error');
        }
    }

    $('search').addEventListener('input', render);
    load();
})();
