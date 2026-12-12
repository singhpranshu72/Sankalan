/* Renders a compile/run result (from /api/execute) into a dark output panel. */
const RunOutput = (() => {
    const STATUS_LABEL = {
        SUCCESS: 'Success',
        COMPILATION_ERROR: 'Compilation error',
        RUNTIME_ERROR: 'Runtime error',
        TIMEOUT: 'Time limit exceeded',
        INTERNAL_ERROR: 'Internal error',
        ACCEPTED: 'Accepted',
        WRONG_ANSWER: 'Wrong answer',
        TIME_LIMIT_EXCEEDED: 'Time limit exceeded',
    };

    function setStatus(el, cls, text) {
        el.className = 'status ' + cls;
        el.textContent = text ?? STATUS_LABEL[cls] ?? cls;
    }

    function block(outputEl, text, cls, heading) {
        if (heading) {
            const h = document.createElement('div');
            h.className = 'section';
            h.textContent = heading;
            outputEl.appendChild(h);
        }
        const span = document.createElement('span');
        if (cls) span.className = cls;
        span.textContent = text.endsWith('\n') ? text : text + '\n';
        outputEl.appendChild(span);
    }

    function render({ outputEl, statusEl, timingEl }, r) {
        outputEl.textContent = '';
        setStatus(statusEl, r.status);
        const parts = [];
        if (r.compileTimeMs) parts.push(`compile ${r.compileTimeMs} ms`);
        if (r.runTimeMs) parts.push(`run ${r.runTimeMs} ms`);
        if (r.exitCode !== null && r.exitCode !== undefined) parts.push(`exit ${r.exitCode}`);
        if (timingEl) timingEl.textContent = parts.join(' · ');

        const isCE = r.status === 'COMPILATION_ERROR';
        if (r.compileOutput) block(outputEl, r.compileOutput, isCE ? 'err' : 'compile', isCE ? '── compiler errors ──' : '── compiler warnings ──');
        if (r.stdout) block(outputEl, r.stdout, '', r.compileOutput ? '── output ──' : null);
        if (r.stderr) block(outputEl, r.stderr, 'err', '── stderr ──');
        if (!r.compileOutput && !r.stdout && !r.stderr) block(outputEl, '(no output)', 'section');
    }

    return { render, setStatus, block, STATUS_LABEL };
})();
