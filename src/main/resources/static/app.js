'use strict';
const $ = id => document.getElementById(id);
const state = { data: null, page: 'overview', filter: 'active', search: '', busy: false, selected: null, signature: '' };
const labels = { AVAILABLE: 'Свободен', BUSY: 'На заказе', OFFLINE: 'Не в сети', WAITING: 'В очереди', ASSIGNED: 'Назначен', IN_PROGRESS: 'В пути', COMPLETED: 'Завершён', CANCELLED: 'Отменён' };
const money = n => new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 2 }).format(Number(n));
const escape = v => String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const initials = n => n.split(/\s+/).slice(0, 2).map(x => x[0]).join('');
const badge = status => `<span class="badge ${escape(status)}">${escape(labels[status] || status)}</span>`;
const active = o => !['COMPLETED', 'CANCELLED'].includes(o.status);
function notify(message) { $('toast').textContent = message; $('toast').classList.add('show'); clearTimeout(notify.timer); notify.timer = setTimeout(() => $('toast').classList.remove('show'), 3500); }
async function api(path, body) {
 const response = await fetch('/api' + path, body === undefined ? {} : {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
 if (!response.ok) { let error; try { error = await response.json(); } catch {} throw new Error(error?.message || 'Не удалось выполнить запрос. Попробуйте ещё раз.'); }
 return response.status === 204 || response.headers.get('content-length') === '0' ? null : response.text().then(t => t ? JSON.parse(t) : null);
}
async function refresh(force = false) {
 if (state.busy) return; state.busy = true;
 try {
  const data = await api('/state'); state.data = data;
  const signature = JSON.stringify([data.drivers, data.passengers, data.orders, data.trips, data.report]);
  if (force || signature !== state.signature) { state.signature = signature; render(); }
  $('connection').textContent = 'Система на линии'; $('connection').classList.remove('disconnected');
  $('error-banner').hidden = true;
  $('map-update').textContent = 'Обновлено в ' + new Date().toLocaleTimeString('ru-RU', {hour:'2-digit',minute:'2-digit'});
 } catch (e) {
  $('connection').textContent = 'Нет соединения'; $('connection').classList.add('disconnected');
  $('error-banner').textContent = state.data ? 'Соединение с сервером потеряно. На экране последние полученные данные.' : 'Не удалось загрузить данные. Проверьте, что Java-сервер запущен.';
  $('error-banner').hidden = false;
 } finally { state.busy = false; }
}
function render() {
 if (!state.data) return;
 const {drivers, orders, report} = state.data;
 const ongoing = orders.filter(active);
 $('stat-active').textContent = ongoing.length;
 $('stat-waiting').textContent = orders.filter(o => o.status === 'WAITING').length + ' ожидают назначения';
 $('stat-drivers').innerHTML = drivers.filter(d => d.status === 'AVAILABLE').length + '<em> / ' + drivers.length + '</em>';
 $('stat-total-drivers').textContent = drivers.filter(d => d.status === 'BUSY').length + ' на заказе · ' + drivers.filter(d => d.status === 'OFFLINE').length + ' не в сети';
 $('stat-completed').textContent = report.drivers.reduce((sum,d) => sum + d.trips, 0);
 $('stat-income').innerHTML = money(report.drivers.reduce((sum,d) => sum + Number(d.income), 0)) + ' <em>₸</em>';
 $('nav-count').textContent = ongoing.length; $('active-count').textContent = ongoing.length;
 $('drivers-subtitle').textContent = drivers.length + ' в автопарке';
 $('drivers-list').innerHTML = drivers.slice(0,4).map(driverRow).join('') || '<p class="empty">Добавьте первого водителя</p>';
 $('driver-cards').innerHTML = drivers.map((d,i) => `<article class="driver-card">${driverRow(d,i)}<div class="driver-details"><span>${escape(d.vehicle.plate)} · ${d.location.x}, ${d.location.y}</span><button class="action" data-online="${d.id}" data-value="${d.status === 'OFFLINE'}" ${d.status === 'BUSY' ? 'disabled title="Сначала завершите поездку"' : ''}>${d.status === 'OFFLINE' ? 'Выйти на линию' : 'Уйти с линии'}</button></div></article>`).join('');
 $('report-body').innerHTML = report.drivers.map(d => `<tr><td><strong>${escape(d.name)}</strong></td><td>${d.trips}</td><td>${money(d.income)} ₸</td><td>${d.averageRating ? '★ ' + d.averageRating.toFixed(1) : 'Нет оценок'}</td></tr>`).join('') || '<tr><td colspan="4">Пока нет водителей</td></tr>';
 renderOrders(); renderMap();
}
function driverRow(d,i) { return `<div class="driver-row"><span class="avatar color-${i%4}">${escape(initials(d.name))}</span><div class="driver-info"><strong>${escape(d.name)}</strong><small>${escape(d.vehicle.model)} · ${d.vehicle.tariff === 'COMFORT' ? 'Комфорт' : 'Эконом'}</small></div>${badge(d.status)}</div>`; }
function renderOrders() {
 const {orders, trips, drivers, passengers} = state.data;
 const filtered = orders.filter(o => state.filter === 'active' ? active(o) : !active(o)).filter(o => {
  const p = passengers.find(p => p.id === o.passengerId); return `${o.id} ${p?.name || ''}`.toLowerCase().includes(state.search);
 }).slice().reverse();
 $('orders-body').innerHTML = filtered.map(o => {
  const p = passengers.find(p => p.id === o.passengerId);
  const trip = trips.filter(t => t.orderId === o.id).sort((a,b) => b.id-a.id)[0];
  const driver = drivers.find(d => d.id === trip?.driverId);
  let action = '';
  if (trip?.status === 'CREATED') action = trip.acceptedAt ? `<button class="action" data-trip="${trip.id}" data-action="start">Начать</button>` : `<button class="action" data-trip="${trip.id}" data-action="accept">Принять</button>`;
  if (trip?.status === 'IN_PROGRESS') action = `<button class="action" data-trip="${trip.id}" data-action="complete">Завершить</button>`;
  if (['WAITING','ASSIGNED'].includes(o.status)) action += `<button class="action cancel" data-cancel="${o.id}">Отменить</button>`;
  if (trip?.status === 'COMPLETED') action = trip.rating ? `<span class="subtle">★ ${trip.rating} / 5</span>` : `<button class="action" data-rate="${trip.id}">Поставить 5 ★</button>`;
  return `<tr><td><strong>#${String(o.id).padStart(3,'0')} · ${escape(p?.name || 'Пассажир')}</strong><small>${o.tariff === 'COMFORT' ? 'Комфорт' : 'Эконом'} · ${new Date(o.createdAt).toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit'})}</small></td><td><div class="route-line">${o.pickup.x}, ${o.pickup.y}</div><div class="route-line">${o.destination.x}, ${o.destination.y}</div></td><td>${driver ? escape(driver.name) : '<span class="subtle">Ищем водителя…</span>'}</td><td>${badge(o.status)}</td><td><strong>${money(o.price)} ₸</strong>${Number(o.surge)>1 ? `<small>Спрос ×${money(o.surge)}</small>` : '<small>Базовая цена</small>'}</td><td><div class="actions">${action || '—'}</div></td></tr>`;
 }).join('');
 $('orders-empty').hidden = filtered.length !== 0;
 $('orders-empty').querySelector('h3').textContent = state.search ? 'Заказы не найдены' : state.filter === 'history' ? 'История пока пуста' : 'Здесь начинается следующая поездка';
 $('orders-total').textContent = 'Показано заказов: ' + filtered.length;
}
function renderMap() {
 const {drivers,orders} = state.data;
 const position = n => Math.max(5, Math.min(95, 8 + n*8.4));
 $('map-markers').innerHTML = drivers.map(d => `<button class="map-marker ${d.status==='BUSY'?'busy':d.status==='OFFLINE'?'offline':''} ${state.selected===d.id?'selected':''}" style="left:${position(d.location.x)}%;top:${100-position(d.location.y)}%" data-map="${d.id}" title="${escape(d.name)} · ${escape(labels[d.status])}" aria-label="${escape(d.name)}">${escape(initials(d.name))}<small>${escape(d.vehicle.plate)}</small></button>`).join('');
 const route = orders.filter(active).slice(-1)[0];
 $('map-routes').innerHTML = route ? `<line x1="${position(route.pickup.x)*7}" y1="${(100-position(route.pickup.y))*3.3}" x2="${position(route.destination.x)*7}" y2="${(100-position(route.destination.y))*3.3}" stroke="#a4bb69" stroke-width="3" stroke-dasharray="7 5"/><circle cx="${position(route.destination.x)*7}" cy="${(100-position(route.destination.y))*3.3}" r="5" fill="#667f49"/>` : '';
}
function page(name) {
 state.page = name;
 const settings = {overview:['Обзор','Всё под контролем','Водители, заказы и поездки — в одном рабочем пространстве.'],orders:['Заказы','Каждая поездка на виду','Управляйте очередью и следите за выполнением заказов.'],drivers:['Водители','Люди, которые везут','Ваш автопарк: автомобили, координаты и выход на линию.'],reports:['Отчёты','День в цифрах','Результаты завершённых поездок и оценки пассажиров.']}[name];
 $('crumb').textContent=settings[0]; $('page-title').innerHTML=escape(settings[1])+'<span>.</span>'; $('page-description').textContent=settings[2];
 $('overview-section').hidden=name!=='overview'; $('orders-section').hidden=!['overview','orders'].includes(name); $('drivers-section').hidden=name!=='drivers'; $('reports-section').hidden=name!=='reports';
 document.querySelectorAll('.nav').forEach(b=>b.classList.toggle('active',b.dataset.page===name));
}
function openDialog(id) { const dialog=$(id);dialog.querySelector('.form-error').textContent='';dialog.showModal(); }
document.querySelectorAll('.nav').forEach(b=>b.addEventListener('click',()=>page(b.dataset.page)));
['new-order','empty-order'].forEach(id=>$(id).addEventListener('click',()=>openDialog('order-dialog')));
['add-driver-small','add-driver'].forEach(id=>$(id).addEventListener('click',()=>openDialog('driver-dialog')));
$('all-drivers').addEventListener('click',()=>page('drivers'));
document.querySelectorAll('.close-dialog').forEach(b=>b.addEventListener('click',()=>b.closest('dialog').close()));
document.querySelectorAll('.tab').forEach(b=>b.addEventListener('click',()=>{state.filter=b.dataset.filter;document.querySelectorAll('.tab').forEach(t=>t.classList.toggle('active',t===b));if(state.data)renderOrders();}));
$('search').addEventListener('input',e=>{state.search=e.target.value.toLowerCase().trim();if(state.data)renderOrders();});
for (const [id,path,numbers,message] of [['order-form','/orders',['fromX','fromY','toX','toY','minutes'],'Заказ создан. Подбираем водителя.'],['driver-form','/drivers',['x','y'],'Водитель добавлен и готов к поездкам.']]) {
 $(id).addEventListener('submit',async e=>{e.preventDefault();const form=e.target,button=form.querySelector('[type=submit]');button.disabled=true;form.querySelector('.form-error').textContent='';try {const body=Object.fromEntries(new FormData(form));numbers.forEach(k=>body[k]=Number(body[k]));await api(path,body);form.closest('dialog').close();form.reset();notify(message);await refresh(true);}catch(error){form.querySelector('.form-error').textContent=error.message;}finally{button.disabled=false;}});
}
document.addEventListener('click',async e=>{
 const button=e.target.closest('button');if(!button)return;
 if(button.dataset.map){state.selected=Number(button.dataset.map);renderMap();const driver=state.data.drivers.find(d=>d.id===state.selected);notify(driver.name+' · '+labels[driver.status]);return;}
 let path,body={};
 if(button.dataset.trip)path=`/trips/${button.dataset.trip}/${button.dataset.action}`;
 else if(button.dataset.cancel)path=`/orders/${button.dataset.cancel}/cancel`;
 else if(button.dataset.online){path=`/drivers/${button.dataset.online}/online`;body={online:button.dataset.value==='true'};}
 else if(button.dataset.rate){path=`/trips/${button.dataset.rate}/rating`;body={rating:5};}
 if(!path)return;button.disabled=true;
 try{await api(path,body);notify('Изменения сохранены');await refresh(true);}catch(error){notify(error.message);}finally{button.disabled=false;}
});
$('today').textContent=new Date().toLocaleDateString('ru-RU',{day:'numeric',month:'long',year:'numeric'});
refresh();setInterval(()=>{if(!document.hidden)refresh();},2000);
document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh(true);});
