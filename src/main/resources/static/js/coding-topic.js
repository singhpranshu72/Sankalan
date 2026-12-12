(async () => {
    const user = await App.requireUser('coding');
    const isAdmin = user.role === 'ADMIN';
    const id = App.param('id');
    const $ = (x) => document.getElementById(x);

    let topic;
    try {
        topic = await App.api('/api/subjects/' + id);
    } catch (e) {
        document.querySelector('.container').innerHTML = `<div class="empty">${App.esc(e.message)}</div>`;
        return;
    }
    document.title = topic.name + ' · Sankalan';
    $('crumb').textContent = topic.name;
    $('name').textContent = topic.name;
    $('desc').textContent = topic.description || '';
    if (isAdmin) {
        $('add-p').classList.remove('hidden');
        $('actions-head').classList.remove('hidden');
        $('add-p').addEventListener('click', () => openEditor(null));
    }

    let problems = [];

    async function load() {
        problems = await App.api(`/api/coding/subjects/${id}/problems`);
        render();
    }

    function render() {
        const q = $('search').value.trim().toLowerCase();
        const d = $('difficulty').value;
        const list = problems.filter((p) => (!q || p.title.toLowerCase().includes(q)) && (!d || p.difficulty === d));
        const solved = problems.filter((p) => p.solved).length;
        $('summary').textContent = `${solved} / ${problems.length} solved`;
        $('empty').classList.toggle('hidden', list.length > 0);
        $('empty').textContent = problems.length ? 'No matches.'
            : (isAdmin ? 'No problems yet. Click “New problem” to add one.' : 'No problems in this topic yet.');
        $('rows').innerHTML = list.map((p) => `
            <tr class="clickable" data-id="${p.id}">
                <td class="muted">${problems.indexOf(p) + 1}</td>
                <td><b>${App.esc(p.title)}</b></td>
                <td><span class="badge ${p.difficulty}">${p.difficulty}</span></td>
                <td>${p.solved ? '<span style="color:var(--success);font-weight:600">✓ Solved</span>' : '<span class="muted">-</span>'}</td>
                ${isAdmin ? `<td><button class="btn small ghost" data-edit="${p.id}">Edit</button>
                    <button class="btn small danger" data-del="${p.id}">Delete</button></td>` : ''}
            </tr>`).join('');
        $('rows').querySelectorAll('tr').forEach((tr) => tr.addEventListener('click', (e) => {
            if (e.target.closest('button')) return;
            location.href = '/coding-problem.html?id=' + tr.dataset.id;
        }));
        $('rows').querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', async () => {
            try {
                openEditor(await App.api('/api/admin/coding/problems/' + b.dataset.edit));
            } catch (e) {
                App.toast(e.message, 'error');
            }
        }));
        $('rows').querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
            if (!confirm('Delete this problem and all its submissions?')) return;
            try {
                await App.api('/api/admin/coding/problems/' + b.dataset.del, { method: 'DELETE' });
                App.toast('Problem deleted');
                load();
            } catch (e) {
                App.toast(e.message, 'error');
            }
        }));
    }

    function openEditor(p) {
        const m = App.modal(`
            <h2>${p ? 'Edit problem' : 'New problem'}</h2>
            <div class="error-box hidden" id="m-error"></div>
            <div style="display:grid;grid-template-columns:1fr 160px;gap:12px">
                <label class="field"><span>Title</span><input type="text" id="m-title" maxlength="150"></label>
                <label class="field"><span>Difficulty</span>
                    <select id="m-diff"><option>EASY</option><option>MEDIUM</option><option>HARD</option></select></label>
            </div>
            <label class="field"><span>Problem statement (describe input format, output format and constraints)</span>
                <textarea id="m-desc" rows="8"></textarea></label>
            <div style="display:flex;align-items:center;margin-bottom:8px">
                <b style="flex:1">Test cases</b>
                <button class="btn small ghost" id="m-add-tc">+ Add test case</button>
            </div>
            <p class="muted" style="font-size:13px;margin:0 0 10px">“Sample” test cases are shown to students; the others are hidden and used only for judging.
                Output is compared ignoring trailing spaces and blank lines.</p>
            <div id="m-tcs"></div>
            <div class="modal-actions">
                <button class="btn ghost" data-close>Cancel</button>
                <button class="btn admin" id="m-save">Save problem</button>
            </div>`, { wide: true });
        const el = m.el;
        el.querySelector('#m-title').value = p?.title || '';
        el.querySelector('#m-diff').value = p?.difficulty || 'EASY';
        el.querySelector('#m-desc').value = p?.description || '';
        const tcBox = el.querySelector('#m-tcs');

        function addTc(tc = { input: '', expectedOutput: '', sample: tcBox.children.length === 0 }) {
            const row = document.createElement('div');
            row.className = 'tc-row';
            row.innerHTML = `
                <div class="tc-head">
                    <span class="tc-label"></span>
                    <label style="display:flex;gap:6px;align-items:center;font-weight:500">
                        <input type="checkbox" class="tc-sample"> Sample (visible to students)</label>
                    <span class="spacer"></span>
                    <button class="btn small danger tc-remove">Remove</button>
                </div>
                <div class="tc-grid">
                    <textarea class="code tc-in" rows="3" placeholder="Input (stdin)"></textarea>
                    <textarea class="code tc-out" rows="3" placeholder="Expected output"></textarea>
                </div>`;
            row.querySelector('.tc-in').value = tc.input;
            row.querySelector('.tc-out').value = tc.expectedOutput;
            row.querySelector('.tc-sample').checked = tc.sample;
            row.querySelector('.tc-remove').addEventListener('click', () => { row.remove(); relabel(); });
            tcBox.appendChild(row);
            relabel();
        }
        function relabel() {
            [...tcBox.children].forEach((r, i) => (r.querySelector('.tc-label').textContent = `Test #${i + 1}`));
        }
        (p?.testCases?.length ? p.testCases : [undefined]).forEach((tc) => addTc(tc));
        el.querySelector('#m-add-tc').addEventListener('click', () => addTc());

        el.querySelector('#m-save').addEventListener('click', async () => {
            const err = el.querySelector('#m-error');
            const body = {
                title: el.querySelector('#m-title').value,
                difficulty: el.querySelector('#m-diff').value,
                description: el.querySelector('#m-desc').value,
                testCases: [...tcBox.children].map((r) => ({
                    input: r.querySelector('.tc-in').value,
                    expectedOutput: r.querySelector('.tc-out').value,
                    sample: r.querySelector('.tc-sample').checked,
                })),
            };
            const fail = (msg) => { err.textContent = msg; err.classList.remove('hidden'); el.scrollTop = 0; };
            if (!body.title.trim() || !body.description.trim()) return fail('Title and problem statement are required.');
            if (!body.testCases.length) return fail('Add at least one test case.');
            if (body.testCases.some((t) => !t.expectedOutput.trim())) return fail('Every test case needs an expected output.');
            try {
                if (p) await App.api('/api/admin/coding/problems/' + p.id, { method: 'PUT', body });
                else await App.api(`/api/admin/coding/subjects/${id}/problems`, { method: 'POST', body });
                m.close();
                App.toast('Problem saved');
                load();
            } catch (e) {
                fail(e.message);
            }
        });
    }

    $('search').addEventListener('input', render);
    $('difficulty').addEventListener('change', render);
    load().catch((e) => App.toast(e.message, 'error'));
})();
