(async () => {
    const user = await App.requireUser('mcq');
    const isAdmin = user.role === 'ADMIN';
    const id = App.param('id');
    const $ = (x) => document.getElementById(x);
    const LETTERS = ['A', 'B', 'C', 'D'];

    let subject;
    try {
        subject = await App.api('/api/subjects/' + id);
    } catch (e) {
        document.querySelector('.container').innerHTML = `<div class="empty">${App.esc(e.message)}</div>`;
        return;
    }
    document.title = subject.name + ' · Sankalan';
    $('crumb').textContent = subject.name;
    $('name').textContent = subject.name;
    $('desc').textContent = subject.description || '';
    $('start').href = '/mcq-test.html?id=' + id;
    if (isAdmin) {
        $('start').textContent = 'Preview test →';
        $('admin-card').classList.remove('hidden');
    }

    function renderDetails(count) {
        $('details').innerHTML = `
            <div class="score-tile"><div class="v">${count}</div><div class="k">Questions</div></div>
            <div class="score-tile"><div class="v">${count}</div><div class="k">Minutes</div></div>
            <div class="score-tile"><div class="v">${count}</div><div class="k">Max marks</div></div>
            <div class="score-tile"><div class="v">0</div><div class="k">Negative marking</div></div>`;
        $('start').classList.toggle('hidden', count === 0);
    }
    renderDetails(subject.itemCount);

    async function loadAttempts() {
        const list = await App.api(`/api/mcq/subjects/${id}/attempts`);
        $('attempts').innerHTML = list.length
            ? `<table class="table"><thead><tr><th>Date</th><th>Score</th><th>Correct</th><th>Wrong</th><th>Skipped</th><th>Time</th></tr></thead>
               <tbody>${list.map((a) => `<tr>
                    <td>${App.fmtDate(a.submittedAt)}</td>
                    <td><b>${a.correct}/${a.total}</b> (${Math.round((a.correct / a.total) * 100)}%)</td>
                    <td style="color:var(--success)">${a.correct}</td>
                    <td style="color:var(--danger)">${a.wrong}</td>
                    <td>${a.unattempted}</td>
                    <td>${App.fmtDuration(a.timeTakenSeconds)}</td></tr>`).join('')}</tbody></table>`
            : '<p class="muted">You haven\'t taken this test yet.</p>';
    }
    loadAttempts().catch((e) => App.toast(e.message, 'error'));

    // ---------------- admin: question bank ----------------
    if (!isAdmin) return;

    let questions = [];

    async function loadQuestions() {
        questions = await App.api(`/api/admin/mcq/subjects/${id}/questions`);
        $('q-count').textContent = `(${questions.length})`;
        renderDetails(questions.length);
        $('questions').innerHTML = questions.length
            ? questions.map((q, i) => `
                <div class="q-admin">
                    <div class="q-head">
                        <span class="muted">Q${i + 1}.</span>
                        <div class="q-text">${App.esc(q.questionText)}</div>
                        <button class="btn small ghost" data-edit="${q.id}">Edit</button>
                        <button class="btn small danger" data-del="${q.id}">Delete</button>
                    </div>
                    <ol type="A">${q.options.map((o, j) => `<li class="${j === q.correctOption ? 'correct' : ''}">${App.esc(o)}${j === q.correctOption ? ' ✓' : ''}</li>`).join('')}</ol>
                    ${q.explanation ? `<div class="muted" style="font-size:13px;margin-top:6px">Explanation: ${App.esc(q.explanation)}</div>` : ''}
                </div>`).join('')
            : '<div class="empty">No questions yet. Click “Add question” to create the first one.</div>';

        $('questions').querySelectorAll('[data-edit]').forEach((b) =>
            b.addEventListener('click', () => openEditor(questions.find((q) => q.id == b.dataset.edit))));
        $('questions').querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
            if (!confirm('Delete this question?')) return;
            try {
                await App.api('/api/admin/mcq/questions/' + b.dataset.del, { method: 'DELETE' });
                App.toast('Question deleted');
                loadQuestions();
            } catch (e) {
                App.toast(e.message, 'error');
            }
        }));
    }

    function openEditor(q) {
        const m = App.modal(`
            <h2>${q ? 'Edit question' : 'Add question'}</h2>
            <div class="error-box hidden" id="m-error"></div>
            <label class="field"><span>Question</span><textarea id="m-text" rows="3"></textarea></label>
            <div class="field"><span style="display:block;font-size:13px;font-weight:600;margin-bottom:6px">
                Options: select the correct answer</span>
                ${LETTERS.map((l, i) => `
                    <div class="option-row">
                        <input type="radio" name="m-correct" value="${i}" ${(q ? q.correctOption : 0) === i ? 'checked' : ''} title="Mark as correct">
                        <span class="letter">${l}</span>
                        <input type="text" class="m-opt" maxlength="500" placeholder="Option ${l}">
                    </div>`).join('')}
            </div>
            <label class="field"><span>Explanation (optional)</span><textarea id="m-expl" rows="2"></textarea></label>
            <div class="modal-actions">
                <button class="btn ghost" data-close>Cancel</button>
                ${q ? '' : '<button class="btn ghost" id="m-save-next">Save &amp; add another</button>'}
                <button class="btn admin" id="m-save">Save</button>
            </div>`);
        const el = m.el;
        const opts = [...el.querySelectorAll('.m-opt')];
        el.querySelector('#m-text').value = q?.questionText || '';
        el.querySelector('#m-expl').value = q?.explanation || '';
        opts.forEach((o, i) => (o.value = q?.options[i] || ''));
        el.querySelector('#m-text').focus();

        async function save(again) {
            const err = el.querySelector('#m-error');
            const body = {
                questionText: el.querySelector('#m-text').value,
                options: opts.map((o) => o.value),
                correctOption: Number(el.querySelector('input[name=m-correct]:checked').value),
                explanation: el.querySelector('#m-expl').value,
            };
            if (!body.questionText.trim() || body.options.some((o) => !o.trim())) {
                err.textContent = 'Please fill in the question and all four options.';
                err.classList.remove('hidden');
                return;
            }
            try {
                if (q) await App.api('/api/admin/mcq/questions/' + q.id, { method: 'PUT', body });
                else await App.api(`/api/admin/mcq/subjects/${id}/questions`, { method: 'POST', body });
                m.close();
                App.toast('Question saved');
                await loadQuestions();
                if (again) openEditor();
            } catch (e) {
                err.textContent = e.message;
                err.classList.remove('hidden');
            }
        }
        el.querySelector('#m-save').addEventListener('click', () => save(false));
        el.querySelector('#m-save-next')?.addEventListener('click', () => save(true));
    }

    $('add-q').addEventListener('click', () => openEditor());
    loadQuestions().catch((e) => App.toast(e.message, 'error'));
})();
