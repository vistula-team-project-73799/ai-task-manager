// AI Task Manager - browser client.
// Talks only to our own REST API (/api/...). The login token is kept in localStorage
// and sent as "Authorization: Bearer <token>". The Claude API key never reaches the browser.

const TOKEN_KEY = 'atm_token';
const $ = (id) => document.getElementById(id);

let categories = [];
let editingId = null;           // id of the task in the form, null = new task
let pendingSuggestion = null;   // suggestion shown to the user and not yet decided
let appliedSuggestion = null;   // { id, source, categoryId, priority, subtasks }
let registerMode = false;

// ---------- helpers ----------

function showMessage(text, type) {
    $('message').textContent = text || '';
    $('message').className = type || '';
}

// fetch wrapper: adds the token, parses JSON, turns API errors into readable messages
async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json' };
    const token = localStorage.getItem(TOKEN_KEY);
    if (token) headers['Authorization'] = 'Bearer ' + token;

    const res = await fetch(path, { ...options, headers });
    if (res.status === 401 && token) {   // token expired or invalid
        logout('Your session has expired, please log in again.');
        throw new Error('Not logged in');
    }
    if (res.status === 204) return null;
    const body = await res.json().catch(() => null);
    if (!res.ok) {
        let text = body && body.message ? body.message : 'Request failed (' + res.status + ')';
        if (body && body.fieldErrors && Object.keys(body.fieldErrors).length > 0) {
            text += ': ' + Object.entries(body.fieldErrors).map(([f, m]) => f + ' - ' + m).join(', ');
        }
        throw new Error(text);
    }
    return body;
}

function el(tag, text, className) {
    const node = document.createElement(tag);
    if (text !== undefined && text !== null) node.textContent = text; // textContent: never HTML, no XSS
    if (className) node.className = className;
    return node;
}

// ---------- login / register ----------

function setAuthMode(register) {
    registerMode = register;
    $('auth-title').textContent = register ? 'Create account' : 'Log in';
    $('auth-submit').textContent = register ? 'Register' : 'Log in';
    $('auth-toggle').textContent = register ? 'Have an account? Log in' : 'No account? Register';
    $('auth-name').hidden = !register;
    $('auth-name').required = register;
}

$('auth-toggle').addEventListener('click', (e) => {
    e.preventDefault();
    setAuthMode(!registerMode);
});

$('auth-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const payload = { email: $('auth-email').value, password: $('auth-password').value };
    if (registerMode) payload.displayName = $('auth-name').value;
    try {
        const result = await api(registerMode ? '/api/auth/register' : '/api/auth/login',
            { method: 'POST', body: JSON.stringify(payload) });
        localStorage.setItem(TOKEN_KEY, result.token);
        $('auth-form').reset();
        showMessage('');
        await startApp(result.user);
    } catch (err) {
        showMessage(err.message, 'error');
    }
});

function logout(text) {
    localStorage.removeItem(TOKEN_KEY);
    $('app-view').hidden = true;
    $('user-box').hidden = true;
    $('auth-view').hidden = false;
    showMessage(text || '', text ? 'error' : '');
}
$('logout-btn').addEventListener('click', () => logout());

async function startApp(user) {
    $('auth-view').hidden = true;
    $('app-view').hidden = false;
    $('user-box').hidden = false;
    $('user-name').textContent = user.displayName;
    await loadCategories();
    await refresh();
}

// ---------- categories ----------

async function loadCategories() {
    categories = await api('/api/categories');
    const formSelect = $('task-category');
    const filterSelect = $('filter-category');
    formSelect.innerHTML = '';
    filterSelect.innerHTML = '';
    formSelect.append(new Option('No category', ''));
    filterSelect.append(new Option('All categories', ''));
    categories.forEach((c) => {
        formSelect.append(new Option(c.name, c.id));
        filterSelect.append(new Option(c.name, c.id));
    });
}

// ---------- tasks ----------

async function refresh() {
    await Promise.all([loadTasks(), loadSummary()]);
}

async function loadTasks() {
    const params = new URLSearchParams();
    if ($('filter-q').value.trim()) params.set('q', $('filter-q').value.trim());
    if ($('filter-status').value) params.set('status', $('filter-status').value);
    if ($('filter-priority').value) params.set('priority', $('filter-priority').value);
    if ($('filter-category').value) params.set('categoryId', $('filter-category').value);
    try {
        const tasks = await api('/api/tasks?' + params.toString());
        renderTasks(tasks);
    } catch (err) {
        showMessage(err.message, 'error');
    }
}

async function loadSummary() {
    try {
        const stats = await api('/api/stats');
        const s = stats.summary;
        const box = $('summary');
        box.innerHTML = '';
        [['Total', s.total], ['To do', s.todo], ['In progress', s.inProgress], ['Done', s.done],
            ['Overdue', s.overdue], ['Completed', s.completionRate + '%']].forEach(([label, value]) => {
            const card = el('div', null, 'stat');
            card.append(el('b', String(value)), el('span', label, 'muted'));
            box.append(card);
        });
    } catch (err) {
        showMessage(err.message, 'error');
    }
}

function renderTasks(tasks) {
    const list = $('task-list');
    list.innerHTML = '';
    if (tasks.length === 0) {
        list.append(el('p', 'No tasks yet.', 'muted'));
        return;
    }
    tasks.forEach((task) => list.append(renderTask(task)));
}

function renderTask(task) {
    const item = el('div', null, 'task ' + task.status);
    item.append(el('h3', task.title));

    const meta = el('p', null, 'row');
    meta.append(el('span', task.priority, 'badge ' + task.priority));
    meta.append(el('span', task.categoryName || 'No category', 'muted'));
    if (task.dueDate) meta.append(el('span', 'Due ' + task.dueDate, task.overdue ? 'overdue' : 'muted'));
    item.append(meta);

    if (task.description) item.append(el('p', task.description));

    // subtasks with checkboxes
    const ul = el('ul', null, 'subtasks');
    task.subtasks.forEach((st) => {
        const li = el('li');
        const box = document.createElement('input');
        box.type = 'checkbox';
        box.checked = st.done;
        box.addEventListener('change', () => run(() => api(`/api/tasks/${task.id}/subtasks/${st.id}`,
            { method: 'PATCH', body: JSON.stringify({ done: box.checked }) })));
        const remove = el('button', '×', 'link');
        remove.title = 'Delete subtask';
        remove.addEventListener('click', () => run(() => api(`/api/tasks/${task.id}/subtasks/${st.id}`, { method: 'DELETE' })));
        li.append(box, el('span', st.title, st.done ? 'done' : ''), remove);
        ul.append(li);
    });
    item.append(ul);

    // actions
    const actions = el('div', null, 'row');
    const status = document.createElement('select');
    [['TODO', 'To do'], ['IN_PROGRESS', 'In progress'], ['DONE', 'Done']].forEach(([v, t]) => status.append(new Option(t, v)));
    status.value = task.status;
    status.addEventListener('change', () => run(() => api(`/api/tasks/${task.id}/status`,
        { method: 'PATCH', body: JSON.stringify({ status: status.value }) })));

    const newSubtask = document.createElement('input');
    newSubtask.placeholder = 'New subtask';
    const addSub = el('button', 'Add', 'secondary');
    addSub.addEventListener('click', () => {
        if (!newSubtask.value.trim()) return;
        run(() => api(`/api/tasks/${task.id}/subtasks`, { method: 'POST', body: JSON.stringify({ title: newSubtask.value }) }));
    });

    const edit = el('button', 'Edit', 'secondary');
    edit.addEventListener('click', () => startEdit(task));
    const del = el('button', 'Delete', 'danger');
    del.addEventListener('click', () => run(() => api(`/api/tasks/${task.id}`, { method: 'DELETE' })));

    actions.append(status, newSubtask, addSub, edit, del);
    item.append(actions);
    return item;
}

// runs an API call, shows errors, then reloads the list
async function run(action) {
    try {
        await action();
        showMessage('');
    } catch (err) {
        showMessage(err.message, 'error');
    }
    await refresh();
}

// ---------- create / edit form ----------

function currentSubtasksNormalized() {
    return $('task-subtasks').value
        .split('\n')
        .map((s) => s.trim())
        .filter(Boolean);
}

function isSuggestionModified() {
    if (!appliedSuggestion) return false;
    const currentCategory = $('task-category').value ? Number($('task-category').value) : null;
    const currentPriority = $('task-priority').value;
    const currentSubtasks = currentSubtasksNormalized();
    return currentCategory !== appliedSuggestion.categoryId
        || currentPriority !== appliedSuggestion.priority
        || JSON.stringify(currentSubtasks) !== JSON.stringify(appliedSuggestion.subtasks);
}

function syncAppliedBanner() {
    const banner = $('applied-banner');
    if (!banner) return;
    if (!appliedSuggestion || editingId !== null) {
        banner.hidden = true;
        banner.classList.remove('edited');
        return;
    }
    const edited = isSuggestionModified();
    const label = appliedSuggestion.source === 'AI' ? 'Claude suggestion' : 'Rules fallback';
    $('applied-text').textContent = edited
        ? `Applied ${label} (modified before saving)`
        : `Applied ${label} (unchanged)`;
    banner.hidden = false;
    banner.classList.toggle('edited', edited);
}

function formPayload() {
    const subtasks = currentSubtasksNormalized();
    return {
        title: $('task-title').value,
        description: $('task-description').value,
        categoryId: $('task-category').value ? Number($('task-category').value) : null,
        priority: $('task-priority').value,
        dueDate: $('task-due').value || null,
        subtasks: editingId === null ? subtasks : null   // subtasks are edited on the task itself
    };
}

function startEdit(task) {
    editingId = task.id;
    appliedSuggestion = null;
    syncAppliedBanner();
    $('form-title').textContent = 'Edit task';
    $('task-submit').textContent = 'Save changes';
    $('cancel-edit').hidden = false;
    $('task-title').value = task.title;
    $('task-description').value = task.description || '';
    $('task-category').value = task.categoryId || '';
    $('task-priority').value = task.priority;
    $('task-due').value = task.dueDate || '';
    $('task-subtasks').value = '';
    $('task-subtasks').hidden = true;
    $('task-title').focus();
}

function resetForm() {
    editingId = null;
    appliedSuggestion = null;
    $('task-form').reset();
    $('form-title').textContent = 'New task';
    $('task-submit').textContent = 'Add task';
    $('cancel-edit').hidden = true;
    $('task-subtasks').hidden = false;
    syncAppliedBanner();
}
$('cancel-edit').addEventListener('click', resetForm);

$('clear-applied').addEventListener('click', () => {
    appliedSuggestion = null;
    syncAppliedBanner();
});

['task-category', 'task-priority', 'task-subtasks'].forEach((id) => {
    $(id).addEventListener('input', syncAppliedBanner);
    $(id).addEventListener('change', syncAppliedBanner);
});

$('task-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
        if (editingId === null) {
            const suggestionToConfirm = appliedSuggestion;
            const modified = isSuggestionModified();
            await api('/api/tasks', { method: 'POST', body: JSON.stringify(formPayload()) });
            // the user saved a task built from the suggestion: count it as accepted
            if (suggestionToConfirm) await sendFeedback(suggestionToConfirm.id, true);
            showMessage(
                suggestionToConfirm && modified
                    ? 'Task added (with edited suggestion).'
                    : 'Task added.',
                'ok'
            );
        } else {
            await api('/api/tasks/' + editingId, { method: 'PUT', body: JSON.stringify(formPayload()) });
            showMessage('Task saved.', 'ok');
        }
        resetForm();
        await refresh();
    } catch (err) {
        showMessage(err.message, 'error');
    }
});

// ---------- AI suggestion ----------

$('suggest-btn').addEventListener('click', async () => {
    const title = $('task-title').value.trim();
    if (!title) {
        showMessage('Type a task title first.', 'error');
        return;
    }
    const button = $('suggest-btn');
    button.disabled = true;
    button.textContent = 'Thinking…';
    try {
        pendingSuggestion = await api('/api/ai/suggest', {
            method: 'POST', body: JSON.stringify({ title, description: $('task-description').value })
        });
        showSuggestion(pendingSuggestion);
        showMessage('');
    } catch (err) {
        showMessage(err.message, 'error');
    } finally {
        button.disabled = false;
        button.textContent = '✨ Suggest with AI';
    }
});

function showSuggestion(s) {
    $('suggestion').hidden = false;
    $('sg-source').textContent = s.source === 'AI' ? 'Claude' : 'Rules (fallback)';
    $('sg-source').className = 'badge ' + s.source;
    $('sg-fallback').textContent = s.fallbackReason ? 'AI not used: ' + s.fallbackReason : '';
    $('sg-category').textContent = s.categoryName || 'none';
    $('sg-priority').textContent = s.priority;
    $('sg-reason').textContent = s.reason || '';
    const ul = $('sg-subtasks');
    ul.innerHTML = '';
    s.subtasks.forEach((t) => ul.append(el('li', t)));
}

// copy the suggestion into the form; the user can still change everything before saving
$('sg-apply').addEventListener('click', () => {
    const s = pendingSuggestion;
    if (!s) return;
    $('task-category').value = s.categoryId || '';
    $('task-priority').value = s.priority;
    if (s.subtasks.length > 0) $('task-subtasks').value = s.subtasks.join('\n');
    const normalizedSubtasks = s.subtasks.map((t) => t.trim()).filter(Boolean);
    appliedSuggestion = {
        id: s.suggestionId,
        source: s.source,
        categoryId: s.categoryId ?? null,
        priority: s.priority,
        subtasks: normalizedSubtasks
    };
    $('suggestion').hidden = true;
    pendingSuggestion = null;
    syncAppliedBanner();
});

$('sg-dismiss').addEventListener('click', async () => {
    if (pendingSuggestion) await sendFeedback(pendingSuggestion.suggestionId, false);
    $('suggestion').hidden = true;
    pendingSuggestion = null;
});

async function sendFeedback(id, accepted) {
    try {
        await api(`/api/ai/suggestions/${id}/feedback`, { method: 'POST', body: JSON.stringify({ accepted }) });
    } catch (err) {
        console.warn('feedback not saved', err);
    }
}

// ---------- filters ----------

['filter-status', 'filter-priority', 'filter-category'].forEach((id) => $(id).addEventListener('change', loadTasks));
let searchTimer = null;
$('filter-q').addEventListener('input', () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(loadTasks, 300);   // wait until the user stops typing
});

// ---------- start ----------

(async function init() {
    setAuthMode(false);
    if (!localStorage.getItem(TOKEN_KEY)) return;
    try {
        const user = await api('/api/me');
        await startApp(user);
    } catch (err) {
        logout();
    }
})();
