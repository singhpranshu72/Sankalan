/*
 * Code editor wrapper: Monaco (VS Code's editor) from the CDN, falling back to a
 * plain <textarea> if the CDN can't be reached.
 *
 *   const ed = await CodeEditor.create(hostEl, fallbackTextareaEl, { onChange, onRun });
 *   ed.get(); ed.set(text); ed.setMode('java');
 */
const CodeEditor = (() => {
    const MONACO_BASE = 'https://cdn.jsdelivr.net/npm/monaco-editor@0.52.2/min/vs';
    let monacoPromise = null;

    function loadMonaco() {
        if (monacoPromise) return monacoPromise;
        monacoPromise = new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.src = MONACO_BASE + '/loader.js';
            const timer = setTimeout(() => reject(new Error('timeout')), 8000);
            script.onload = () => {
                window.require.config({ paths: { vs: MONACO_BASE } });
                window.require(['vs/editor/editor.main'], () => {
                    clearTimeout(timer);
                    resolve(window.monaco);
                }, (err) => {
                    clearTimeout(timer);
                    reject(err);
                });
            };
            script.onerror = () => {
                clearTimeout(timer);
                reject(new Error('Monaco failed to load'));
            };
            document.head.appendChild(script);
        });
        return monacoPromise;
    }

    async function create(host, fallback, { onChange = () => {}, onRun = () => {} } = {}) {
        try {
            const monaco = await loadMonaco();
            const editor = monaco.editor.create(host, {
                theme: 'vs-dark',
                automaticLayout: true,
                fontSize: 14,
                minimap: { enabled: false },
                scrollBeyondLastLine: false,
                tabSize: 4,
            });
            editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, onRun);
            editor.onDidChangeModelContent(onChange);
            return {
                get: () => editor.getValue(),
                set: (v) => editor.setValue(v),
                setMode: (mode) => monaco.editor.setModelLanguage(editor.getModel(), mode),
            };
        } catch {
            fallback.hidden = false;
            host.hidden = true;
            fallback.addEventListener('keydown', (e) => {
                if (e.key === 'Tab') {
                    e.preventDefault();
                    fallback.setRangeText('    ', fallback.selectionStart, fallback.selectionEnd, 'end');
                } else if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
                    e.preventDefault();
                    onRun();
                }
            });
            fallback.addEventListener('input', onChange);
            return {
                get: () => fallback.value,
                set: (v) => (fallback.value = v),
                setMode: () => {},
            };
        }
    }

    return { create };
})();
