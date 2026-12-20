(async () => {
    await App.requireUser('coding');
    const id = App.param('id');
    const $ = (x) => document.getElementById(x);
    const panel = { outputEl: $('output'), statusEl: $('status'), timingEl: $('timing') };
    const codeKey = (lang) => `playground.problem.${id}.${lang}`;

    // ---------- tabs ----------
    document.querySelectorAll('.tabs button').forEach((b) => b.addEventListener('click', () => {
        document.querySelectorAll('.tabs button').forEach((x) => x.classList.toggle('active', x === b));
        $('tab-desc').classList.toggle('hidden', b.dataset.tab !== 'desc');
        $('tab-subs').classList.toggle('hidden', b.dataset.tab !== 'subs');
        if (b.dataset.tab === 'subs') loadSubmissions();
    }));

    // ---------- problem ----------
    let problem;
    try {
        problem = await App.api('/api/coding/problems/' + id);
    } catch (e) {
        $('title').textContent = e.message;
        return;
    }
    document.title = problem.title + ' · Sankalan';
    $('title').textContent = problem.title;
    $('topic-link').textContent = problem.subjectName;
    $('topic-link').href = '/coding-topic.html?id=' + problem.subjectId;
    $('difficulty').textContent = problem.difficulty;
    $('difficulty').classList.add(problem.difficulty);
    $('statement').textContent = problem.description;
    $('samples').innerHTML = problem.samples.map((s, i) => `
        <div class="sample">
            <h4>Example ${i + 1}</h4>
            <div class="io">
                <div><div class="lbl">Input</div><pre>${App.esc(s.input)}</pre></div>
                <div><div class="lbl">Output</div><pre>${App.esc(s.output)}</pre></div>
            </div>
        </div>`).join('');
    if (problem.samples.length) $('stdin').value = problem.samples[0].input;

    // ---------- editor & languages ----------
    let languages = [];
    let current = null;
    const editor = await CodeEditor.create($('editor'), $('fallback-editor'), {
        onChange: () => current && localStorage.setItem(codeKey(current.id), editor.get()),
        onRun: run,
    });

    function selectLanguage(langId) {
        current = languages.find((l) => l.id === langId);
        $('language').value = langId;
        localStorage.setItem('playground.language', langId);
        editor.setMode(current.editorMode);
        editor.set(localStorage.getItem(codeKey(langId)) ?? current.template);
    }

    languages = await App.api('/api/languages');
    for (const l of languages) {
        const opt = document.createElement('option');
        opt.value = l.id;
        opt.textContent = l.available ? l.name : `${l.name} (unavailable)`;
        opt.disabled = !l.available;
        $('language').appendChild(opt);
    }
    const saved = localStorage.getItem('playground.language');
    const initial = languages.find((l) => l.id === saved && l.available) || languages.find((l) => l.available);
    if (initial) selectLanguage(initial.id);
    else App.toast('Code execution is unavailable right now. ' + (languages[0] ? languages[0].version : ''), 'error');
    $('language').addEventListener('change', () => selectLanguage($('language').value));
    $('reset').addEventListener('click', () => {
        if (current && confirm('Replace your code with the starter template?')) editor.set(current.template);
    });

    // ---------- run / submit ----------
    let busy = false;
    function setBusy(b) {
        busy = b;
        $('run').disabled = b;
        $('submit').disabled = b;
    }

    async function run() {
        if (!current || busy) return;
        setBusy(true);
        RunOutput.setStatus(panel.statusEl, 'running', 'Running…');
        panel.timingEl.textContent = '';
        panel.outputEl.textContent = '';
        try {
            const r = await App.api('/api/execute', {
                method: 'POST', body: { language: current.id, code: editor.get(), stdin: $('stdin').value },
            });
            RunOutput.render(panel, r);
        } catch (e) {
            RunOutput.setStatus(panel.statusEl, 'error', 'Error');
            RunOutput.block(panel.outputEl, e.message, 'err');
        } finally {
            setBusy(false);
        }
    }

    async function submit() {
        if (!current || busy) return;
        setBusy(true);
        RunOutput.setStatus(panel.statusEl, 'running', 'Judging…');
        panel.timingEl.textContent = '';
        panel.outputEl.textContent = '';
        try {
            const r = await App.api(`/api/coding/problems/${id}/submit`, {
                method: 'POST', body: { language: current.id, code: editor.get() },
            });
            renderVerdict(r);
            if (!$('tab-subs').classList.contains('hidden')) loadSubmissions();
        } catch (e) {
            RunOutput.setStatus(panel.statusEl, 'error', 'Error');
            RunOutput.block(panel.outputEl, e.message, 'err');
        } finally {
            setBusy(false);
        }
    }

    function renderVerdict(r) {
        const out = panel.outputEl;
        out.textContent = '';
        RunOutput.setStatus(panel.statusEl, r.verdict);
        panel.timingEl.textContent = `${r.passed}/${r.total} tests passed`;
        if (r.verdict === 'COMPILATION_ERROR') {
            RunOutput.block(out, r.compileOutput || 'Compilation failed', 'err', '── compiler errors ──');
            return;
        }
        const head = document.createElement('div');
        head.innerHTML = r.verdict === 'ACCEPTED'
            ? '<b style="color:#81c784">✓ Accepted! All test cases passed.</b>'
            : `<b style="color:#f48771">${App.esc(RunOutput.STATUS_LABEL[r.verdict] || r.verdict)}</b>: passed ${r.passed} of ${r.total} test cases`;
        out.appendChild(head);
        const pills = document.createElement('div');
        pills.className = 'verdict-row';
        pills.innerHTML = r.tests.map((t) => {
            const cls = t.status === 'PASSED' ? '' : t.status === 'SKIPPED' ? 'skip' : t.status === 'TIME_LIMIT_EXCEEDED' ? 'tle' : 'fail';
            const label = t.status === 'PASSED' ? '✓' : t.status === 'SKIPPED' ? 'skipped' : '✗ ' + (RunOutput.STATUS_LABEL[t.status] || t.status);
            return `<span class="tc-pill ${cls}" title="${t.timeMs} ms">#${t.index}${t.sample ? ' (sample)' : ''} ${label}</span>`;
        }).join('');
        out.appendChild(pills);

        // Details for the first failing *sample* test (hidden tests stay hidden).
        const failed = r.tests.find((t) => t.status !== 'PASSED' && t.status !== 'SKIPPED');
        if (failed && failed.sample) {
            RunOutput.block(out, failed.input, '', `── test #${failed.index} input ──`);
            RunOutput.block(out, failed.expected, 'compile', '── expected output ──');
            RunOutput.block(out, failed.actual || '(no output)', 'err', '── your output ──');
            if (failed.stderr) RunOutput.block(out, failed.stderr, 'err', '── stderr ──');
        } else if (failed) {
            RunOutput.block(out, `Test #${failed.index} is a hidden test case. Check edge cases in your solution.`, 'section');
        }
    }

    async function loadSubmissions() {
        const box = $('tab-subs');
        box.innerHTML = '<p class="muted">Loading…</p>';
        try {
            const subs = await App.api(`/api/coding/problems/${id}/submissions`);
            if (!subs.length) {
                box.innerHTML = '<div class="empty">No submissions yet.</div>';
                return;
            }
            box.innerHTML = `<table class="table"><thead><tr><th>When</th><th>Language</th><th>Verdict</th><th>Tests</th><th></th></tr></thead>
                <tbody>${subs.map((s, i) => `<tr>
                    <td>${App.fmtDate(s.submittedAt)}</td>
                    <td>${App.esc(s.language)}</td>
                    <td><span class="status ${s.verdict}">${App.esc(RunOutput.STATUS_LABEL[s.verdict] || s.verdict)}</span></td>
                    <td>${s.passed}/${s.total}</td>
                    <td><button class="btn small ghost" data-i="${i}">Load code</button></td></tr>`).join('')}</tbody></table>`;
            box.querySelectorAll('[data-i]').forEach((b) => b.addEventListener('click', () => {
                const s = subs[Number(b.dataset.i)];
                if (!confirm('Replace the editor contents with this submission?')) return;
                if (languages.some((l) => l.id === s.language && l.available)) selectLanguage(s.language);
                editor.set(s.code);
            }));
        } catch (e) {
            box.innerHTML = `<div class="error-box">${App.esc(e.message)}</div>`;
        }
    }

    $('run').addEventListener('click', run);
    $('submit').addEventListener('click', submit);
    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
            e.preventDefault();
            run();
        }
    });
})();
