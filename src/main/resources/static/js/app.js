const byId = id => document.getElementById(id);

function todayISO() {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

function fillSlots() {
    for (let i = 8; i <= 21; i++) {
        byId('startSlot').add(new Option(i + ':00', String(i)));
    }
    for (let i = 9; i <= 22; i++) {
        byId('endSlot').add(new Option(i + ':00', String(i)));
    }
    byId('startSlot').value = '8';
    byId('endSlot').value = '10';
}

function showMsg(text, isErr) {
    const el = byId('msg');
    el.textContent = text;
    el.className = 'msg ' + (isErr ? 'err' : 'ok');
}

function showLoginMsg(text, isErr) {
    const el = byId('loginMsg');
    el.textContent = text;
    el.className = 'msg ' + (isErr ? 'err' : 'ok');
}

function showLogin() {
    byId('loginPanel').classList.remove('hidden');
    byId('mainPanel').classList.add('hidden');
}

function showMain() {
    byId('loginPanel').classList.add('hidden');
    byId('mainPanel').classList.remove('hidden');
}

function onUnauthorized() {
    showLogin();
    showLoginMsg('登录已失效，请重新登录', true);
}

async function login() {
    const username = byId('username').value.trim();
    const password = byId('password').value;

    if (!username || !password) {
        showLoginMsg('用户名和密码都不能为空', true);
        return;
    }

    const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: username, password: password })
    });
    const body = await res.json();

    if (body.code !== 0) {
        showLoginMsg(body.msg, true);
        return;
    }

    byId('password').value = '';
    showLoginMsg('', false);
    showMain();
    await loadRooms();
    await refreshAll();
}

async function loadRooms() {
    const res = await fetch('/api/rooms');
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    const sel = byId('roomId');
    sel.innerHTML = '';
    body.data.forEach(r => sel.add(new Option(r.name, String(r.id))));
}

async function loadSeats() {
    const params = new URLSearchParams({
        roomId: byId('roomId').value,
        bookDate: byId('bookDate').value,
        startSlot: byId('startSlot').value,
        endSlot: byId('endSlot').value
    });
    const res = await fetch('/api/seats/available?' + params);
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    if (body.code !== 0) {
        showMsg(body.msg, true);
        return;
    }
    renderSeats(body.data);
}

function renderSeats(seats) {
    const box = byId('seats');
    box.innerHTML = '';
    seats.forEach(s => {
        const div = document.createElement('div');
        div.className = 'seat' + (s.available ? '' : ' taken');
        div.textContent = s.seatNo + ' 号';
        if (s.available) {
            div.onclick = () => bookSeat(s.seatId);
        }
        box.appendChild(div);
    });
}

async function loadMyReservations() {
    const res = await fetch('/api/reservations/my');
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    if (body.code !== 0) {
        showMsg(body.msg, true);
        return;
    }
    renderMyReservations(body.data);
}

function renderMyReservations(list) {
    const box = byId('myList');
    box.innerHTML = '';

    if (list.length === 0) {
        const div = document.createElement('div');
        div.className = 'empty';
        div.textContent = '暂无预约';
        box.appendChild(div);
        return;
    }

    list.forEach(item => {
        const row = document.createElement('div');
        row.className = 'my-item';

        const info = document.createElement('span');
        info.textContent = item.roomName + ' · ' + item.seatNo + ' 号 · '
            + item.bookDate + ' · ' + item.startSlot + ':00 - ' + item.endSlot + ':00';

        const actions = document.createElement('div');
        actions.className = 'my-actions';

        if (item.status === 'BOOKED') {
            const checkBtn = document.createElement('button');
            checkBtn.className = 'checkin';
            checkBtn.textContent = '签到';
            if (item.canCheckin) {
                checkBtn.onclick = () => checkinReservation(item.id);
            } else {
                checkBtn.disabled = true;
                checkBtn.title = '不在签到时间内';
            }
            actions.appendChild(checkBtn);

            const cancelBtn = document.createElement('button');
            cancelBtn.className = 'cancel';
            cancelBtn.textContent = '取消';
            if (item.canCancel) {
                cancelBtn.onclick = () => cancelReservation(item.id);
            } else {
                cancelBtn.disabled = true;
                cancelBtn.title = '时段已开始，无法取消';
            }
            actions.appendChild(cancelBtn);
        } else {
            const tag = document.createElement('span');
            const look = {
                CHECKED_IN: ['done', item.checkInTime ? '已签到 ' + item.checkInTime.slice(11, 16) : '已签到'],
                COMPLETED: ['done', '已完成'],
                NO_SHOW: ['warn', '已爽约'],
                CANCELLED: ['expired', '已取消'],
                TEMP_LEFT: ['expired', '暂离中']
            }[item.status] || ['expired', item.status];
            tag.className = 'status-tag ' + look[0];
            tag.textContent = look[1];
            actions.appendChild(tag);
        }

        row.appendChild(info);
        row.appendChild(actions);
        box.appendChild(row);
    });
}

async function refreshAll() {
    await loadSeats();
    await loadMyReservations();
}

async function bookSeat(seatId) {
    const payload = {
        seatId: seatId,
        bookDate: byId('bookDate').value,
        startSlot: Number(byId('startSlot').value),
        endSlot: Number(byId('endSlot').value)
    };
    const res = await fetch('/api/reservations', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    if (body.code === 0) {
        showMsg('已预约：' + body.data.roomName + ' ' + body.data.seatNo + ' 号，'
            + body.data.bookDate + ' ' + body.data.startSlot + ':00 - ' + body.data.endSlot + ':00', false);
    } else {
        showMsg(body.msg, true);
    }
    await refreshAll();
}

async function cancelReservation(id) {
    const res = await fetch('/api/reservations/' + id, { method: 'DELETE' });
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    if (body.code === 0) {
        showMsg('已取消预约', false);
    } else {
        showMsg(body.msg, true);
    }
    await refreshAll();
}

async function checkinReservation(id) {
    const res = await fetch('/api/reservations/' + id + '/checkin', {
        method: 'POST'
    });
    if (res.status === 401) {
        onUnauthorized();
        return;
    }
    const body = await res.json();
    if (body.code === 0) {
        showMsg('签到成功', false);
    } else {
        showMsg(body.msg, true);
    }
    await refreshAll();
}

byId('loginBtn').onclick = login;
byId('username').onkeydown = e => {
    if (e.key === 'Enter') login();
};
byId('password').onkeydown = e => {
    if (e.key === 'Enter') login();
};

byId('logoutBtn').onclick = logout;

byId('refresh').onclick = refreshAll;
byId('roomId').onchange = refreshAll;
byId('bookDate').onchange = refreshAll;
byId('startSlot').onchange = refreshAll;
byId('endSlot').onchange = refreshAll;
byId('bookDate').value = todayISO();
fillSlots();

async function logout() {
    await fetch('/api/auth/logout', { method: 'POST' });
    location.reload();
}

(async () => {
    const res = await fetch('/api/reservations/my');
    if (res.status === 401) {
        showLogin();
        return;
    }
    const body = await res.json();
    showMain();
    await loadRooms();
    await loadSeats();
    if (body.code === 0) {
        renderMyReservations(body.data);
    }
})();
