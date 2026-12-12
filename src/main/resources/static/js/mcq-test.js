(async () => {
    await App.requireUser('mcq');
    const id = App.param('id');
    const $ = (x) => document.getElementById(x);
    const LETTERS = ['A', 'B', 'C', 'D'];

    let test;
    try {
        test = await App.api(`/api/mcq/subjects/${id}/test`);
    } catch (e) {
        $('exam').innerHTML = `<div class="card empty">${App.esc(e.message)}</div>`;
        return;
    }
    document.title = test.subjectName + ' test · Sankalan';
    $('subject-name').textContent = test.subjectName;
    if (!test.questions.length) {
        $('exam').innerHTML = `<div class="card empty">This subject has no questions yet.
            <br><br><a class="btn ghost" href="/mcq-subject.html?id=${id}">Back</a></div>`;
        $('timer').classList.add('hidden');
        return;
    }

    const qs = test.questions;
    const answers = {};      // questionId -> option index
    const marked = new Set(); // questionIds marked for review
    let index = 0;
    let submitted = false;
    const startedAt = Date.now();
    const deadline = startedAt + test.durationSeconds * 1000;

    function renderQuestion() {
        const q = qs[index];
        $('q-no').textContent = `Question ${index + 1} of ${qs.length}`;
        $('q-text').textContent = q.questionText;
        $('q-options').innerHTML = q.options.map((o, i) => `
            <label class="option ${answers[q.id] === i ? 'selected' : ''}" data-i="${i}">
                <input type="radio" name="opt" value="${i}">
                <span class="letter">${LETTERS[i]}</span>
                <span>${App.esc(o)}</span>
            </label>`).join('');
        $('q-options').querySelectorAll('.option').forEach((el) => el.addEventListener('click', () => {
            answers[q.id] = Number(el.dataset.i);
            renderQuestion();
        }));
        $('prev').disabled = index === 0;
        $('next').textContent = index === qs.length - 1 ? 'Save' : 'Save & Next →';
        $('mark').textContent = marked.has(q.id) ? 'Unmark review' : 'Mark for review';
        renderPalette();
    }

    function renderPalette() {
        $('palette').innerHTML = qs.map((q, i) => {
            const cls = [answers[q.id] !== undefined ? 'answered' : '', marked.has(q.id) ? 'marked' : '', i === index ? 'current' : ''].join(' ');
            return `<button class="${cls}" data-i="${i}">${i + 1}</button>`;
        }).join('');
        $('palette').querySelectorAll('button').forEach((b) => b.addEventListener('click', () => {
            index = Number(b.dataset.i);
            renderQuestion();
        }));
        const done = Object.keys(answers).length;
        $('progress-text').textContent = `${done} of ${qs.length} answered`;
    }

    $('prev').addEventListener('click', () => { if (index > 0) { index--; renderQuestion(); } });
    $('next').addEventListener('click', () => { if (index < qs.length - 1) { index++; renderQuestion(); } });
    $('clear').addEventListener('click', () => { delete answers[qs[index].id]; renderQuestion(); });
    $('mark').addEventListener('click', () => {
        const qid = qs[index].id;
        marked.has(qid) ? marked.delete(qid) : marked.add(qid);
        renderQuestion();
    });
    $('submit').addEventListener('click', () => {
        const left = qs.length - Object.keys(answers).length;
        const msg = left ? `You have ${left} unanswered question${left > 1 ? 's' : ''}. Submit anyway?` : 'Submit the test?';
        if (confirm(msg)) submit();
    });

    // ---------- timer ----------
    const timer = setInterval(() => {
        const left = Math.round((deadline - Date.now()) / 1000);
        $('timer').textContent = App.fmtDuration(left);
        $('timer').classList.toggle('low', left <= 60);
        if (left <= 0) {
            clearInterval(timer);
            App.toast('Time is up! Submitting your test…');
            submit();
        }
    }, 250);

    window.addEventListener('beforeunload', (e) => {
        if (!submitted) e.preventDefault();
    });

    // ---------- submit & result ----------
    async function submit() {
        if (submitted) return;
        submitted = true;
        clearInterval(timer);
        $('submit').disabled = true;
        try {
            const result = await App.api(`/api/mcq/subjects/${id}/submit`, {
                method: 'POST',
                body: { answers, timeTakenSeconds: Math.round((Date.now() - startedAt) / 1000) },
            });
            showResult(result);
        } catch (e) {
            submitted = false;
            $('submit').disabled = false;
            App.toast(e.message, 'error');
        }
    }

    function showResult(r) {
        $('exam').classList.add('hidden');
        $('result').classList.remove('hidden');
        $('timer').classList.add('hidden');
        $('progress-text').textContent = 'Submitted';
        $('retry').href = '/mcq-test.html?id=' + id;
        $('back').href = '/mcq-subject.html?id=' + id;
        const pct = Math.round((r.correct / r.total) * 100);
        $('score').innerHTML = `
            <div class="score-tile ${pct >= 40 ? 'good' : 'bad'}"><div class="v">${r.correct}/${r.total}</div><div class="k">Score</div></div>
            <div class="score-tile ${pct >= 40 ? 'good' : 'bad'}"><div class="v">${pct}%</div><div class="k">Percentage</div></div>
            <div class="score-tile good"><div class="v">${r.correct}</div><div class="k">Correct</div></div>
            <div class="score-tile bad"><div class="v">${r.wrong}</div><div class="k">Wrong</div></div>
            <div class="score-tile"><div class="v">${r.unattempted}</div><div class="k">Unattempted</div></div>
            <div class="score-tile"><div class="v">${App.fmtDuration(r.timeTakenSeconds)}</div><div class="k">Time taken</div></div>`;
        $('review').innerHTML = r.review.map((q, i) => {
            const status = q.selected === null ? '<span class="chip">Not answered</span>'
                : q.selected === q.correctOption ? '<span class="chip green">Correct</span>'
                : '<span class="chip" style="background:#fee2e2;color:#991b1b">Wrong</span>';
            return `<div class="review-item">
                <div style="display:flex;gap:10px;align-items:flex-start">
                    <b>Q${i + 1}.</b><div style="flex:1;white-space:pre-wrap">${App.esc(q.questionText)}</div>${status}
                </div>
                ${q.options.map((o, j) => {
                    const cls = j === q.correctOption ? 'correct' : (j === q.selected ? 'wrong' : '');
                    const tag = j === q.correctOption ? ' ✓ correct answer' : (j === q.selected ? ' ✗ your answer' : '');
                    return `<div class="opt ${cls}"><b>${LETTERS[j]}.</b> ${App.esc(o)}<span class="muted">${tag}</span></div>`;
                }).join('')}
                ${q.explanation ? `<div class="explanation"><b>Explanation:</b> ${App.esc(q.explanation)}</div>` : ''}
            </div>`;
        }).join('');
        document.querySelector('.page').scrollTop = 0;
    }

    renderQuestion();
})();
