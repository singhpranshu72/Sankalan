(async () => {
    const $ = (id) => document.getElementById(id);
    const langSelect = $('language');
    const runBtn = $('run');
    const panel = { outputEl: $('output'), statusEl: $('status'), timingEl: $('timing') };
    const STORAGE_PREFIX = 'playground.code.';

    await App.requireUser('home');

    let languages = [];
    let current = null;

    const editor = await CodeEditor.create($('editor'), $('fallback-editor'), {
        onChange: () => current && localStorage.setItem(STORAGE_PREFIX + current.id, editor.get()),
        onRun: run,
    });

    function selectLanguage(id) {
        current = languages.find((l) => l.id === id);
        langSelect.value = id;
        $('version').textContent = current.version;
        $('version').title = current.version;
        localStorage.setItem('playground.language', id);
        editor.setMode(current.editorMode);
        editor.set(localStorage.getItem(STORAGE_PREFIX + id) ?? current.template);
    }

    async function run() {
        if (!current || runBtn.disabled) return;
        runBtn.disabled = true;
        RunOutput.setStatus(panel.statusEl, 'running', 'Running…');
        panel.timingEl.textContent = '';
        panel.outputEl.textContent = '';
        try {
            const r = await App.api('/api/execute', {
                method: 'POST',
                body: { language: current.id, code: editor.get(), stdin: $('stdin').value },
            });
            RunOutput.render(panel, r);
        } catch (e) {
            RunOutput.setStatus(panel.statusEl, 'error', 'Error');
            RunOutput.block(panel.outputEl, e.message, 'err');
        } finally {
            runBtn.disabled = false;
        }
    }

    try {
        languages = await App.api('/api/languages');
    } catch (e) {
        RunOutput.setStatus(panel.statusEl, 'error', 'Error');
        panel.outputEl.textContent = 'Failed to load languages: ' + e.message;
        return;
    }
    for (const l of languages) {
        const opt = document.createElement('option');
        opt.value = l.id;
        opt.textContent = l.available ? l.name : `${l.name} (unavailable)`;
        opt.disabled = !l.available;
        langSelect.appendChild(opt);
    }
    const saved = localStorage.getItem('playground.language');
    const initial = languages.find((l) => l.id === saved && l.available) || languages.find((l) => l.available);
    if (initial) {
        selectLanguage(initial.id);
    } else {
        RunOutput.setStatus(panel.statusEl, 'error', 'Unavailable');
        panel.outputEl.textContent = 'Code execution is unavailable right now. ' + (languages[0] ? languages[0].version : '');
    }

    langSelect.addEventListener('change', () => selectLanguage(langSelect.value));
    runBtn.addEventListener('click', run);
    $('reset').addEventListener('click', () => {
        if (current && confirm('Replace your code with the starter template?')) {
            editor.set(current.template);
        }
    });
    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
            e.preventDefault();
            run();
        }
    });
})();
