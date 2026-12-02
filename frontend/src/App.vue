<script setup>
import {ref,computed,onMounted,onUnmounted,watch} from 'vue'
import {useRouter,useRoute} from 'vue-router'
import {api,mutate,nav,roles,fmt} from './ui'
import {form} from './forms'
import DataTable from './DataTable.vue'
import Editor from './Editor.vue'
import EmployeeSpace from './EmployeeSpace.vue'
import Calendar from './Calendar.vue'
import ChartView from './ChartView.vue'
const router=useRouter(),route=useRoute(),page=computed(()=>route.params.page||'home')
const me=ref(null),login=ref(''),password=ref(''),error=ref(''),notice=ref(''),busy=ref(false),ready=ref(false)
const projects=ref([]),staff=ref([]),users=ref([]),selected=ref(null),editor=ref(null),history=ref(null)
const compact=ref(localStorage.getItem('pm-nav')==='1'),reportType=ref('status'),term=ref(''),report=ref(null)
const employeeMenu=[['home','Головна','grid-1x2-fill'],['tasks','Мої завдання','list-check'],['calendar','Мій календар','calendar3']]
router.beforeEach(to=>me.value && !(me.value.role==='EMPLOYEE'?employeeMenu:nav.filter(n=>n[3].includes(roles[me.value.role]))).some(n=>n[0]===(to.params.page||'home'))?'/home':true)
const menu=computed(()=>me.value?.role==='EMPLOYEE'?employeeMenu:nav.filter(n=>n[3].includes(roles[me.value?.role])))
const title=computed(()=>menu.value.find(n=>n[0]===page.value)?.[1]||'Головна')
const manager=computed(()=>me.value?.role==='MANAGER'),admin=computed(()=>me.value?.role==='ADMIN')
const project=computed(()=>projects.value.find(p=>p.id===Number(route.params.id||selected.value)))
const tasks=computed(()=>projects.value.flatMap(p=>p.tasks.map(t=>({...t,projectName:p.name}))))
const active=computed(()=>projects.value.filter(p=>p.status==='IN_PROGRESS'))
const advice=computed(()=>active.value.flatMap(p=>p.advice||[]))
const counts=computed(()=>admin.value?[['Працівники',staff.value.length],['Активні облікові записи',users.value.filter(u=>u.enabled).length],['Заблоковані',users.value.filter(u=>!u.enabled).length]]:manager.value?[['Активні проєкти',active.value.length],['Виконані завдання',tasks.value.filter(t=>t.status==='DONE').length],['Прострочені завдання',tasks.value.filter(t=>t.overdue).length],['Високий ризик',active.value.filter(p=>p.risk?.level==='Високий').length]]:[['Мої завдання',tasks.value.length],['Виконано',tasks.value.filter(t=>t.status==='DONE').length],['Прострочено',tasks.value.filter(t=>t.overdue).length]])
const projectsCols=[['name','Проєкт'],['customer','Замовник'],['manager','Менеджер'],['deadline','Дедлайн'],['status','Статус'],['priority','Пріоритет']]
const taskCols=[['name','Завдання'],['projectName','Проєкт'],['full_name','Виконавець'],['status','Статус'],['progress','%'],['planned_finish_date','План'],['forecast_finish','Прогноз'],['remaining_duration','Залишок, днів'],['slack','Резерв'],['critical','Критичне'],['overdue','Прострочено']]
const adviceCols=[['importance','Важливість'],['subject','Об’єкт'],['action','Рекомендація'],['reason','Причина']]
const data=async url=>(await api.get(url)).data
function fail(e){error.value=e.response?.data?.message||({401:'Перевірте логін і пароль',403:'Недостатньо прав доступу'}[e.response?.status])||'Не вдалося виконати операцію'}
async function refresh(){
 if(admin.value){[staff.value,users.value]=await Promise.all([data('/employees'),data('/users')]);return}
 if(manager.value)staff.value=(await data('/employees')).map(e=>({...e,freeHours:!e.active ? 0 : e.load ? Math.max(0,Math.round(e.load.capacity-e.load.hours)) : null}))
 const list=await data('/projects');projects.value=await Promise.all(list.map(p=>data('/projects/'+p.id)))
 if(!projects.value.some(p=>p.id===selected.value))selected.value=projects.value[0]?.id
}
async function session(){me.value=await data('/me');if(!menu.value.some(n=>n[0]===page.value))await router.replace('/home');await refresh()}
let employeeRefresh
async function refreshEmployee(){
 if(me.value?.role!=='EMPLOYEE'||busy.value||document.hidden)return
 try{await refresh()}catch(e){fail(e)}
}
onMounted(async()=>{
 try{await session()}catch(e){if(e.response?.status!==401)fail(e)}finally{ready.value=true}
 employeeRefresh=window.setInterval(refreshEmployee,60000)
 document.addEventListener('visibilitychange',refreshEmployee)
})
onUnmounted(()=>{
 window.clearInterval(employeeRefresh)
 document.removeEventListener('visibilitychange',refreshEmployee)
})
async function signin(){busy.value=true;error.value='';try{await mutate('post','/login',new URLSearchParams({username:login.value,password:password.value}));password.value='';await session()}catch(e){fail(e)}finally{busy.value=false}}
async function signout(){try{await mutate('post','/logout');location.reload()}catch(e){fail(e)}}
function toggle(){compact.value=!compact.value;localStorage.setItem('pm-nav',compact.value?'1':'0')}
function edit(kind,row={},p=project.value){error.value='';editor.value={...form(kind,row,staff.value,p),kind,id:row.id}}
async function act(fn,msg,after){if(busy.value)return;busy.value=true;error.value='';notice.value='';try{await fn();await refresh();after?.();notice.value=msg}catch(e){fail(e)}finally{busy.value=false}}
function save(f){
 const e=editor.value
 if(e.kind==='taskProject'){
  const chosen=taskDrafts.value.find(p=>p.id===f.projectId)
  if(chosen)edit('task',{},chosen)
  return
 }
 const update=e.kind==='progress'||!!e.id;
 const body=Object.fromEntries(e.fields.map(k=>[k.key,f[k.key]??(k.type==='checkbox'?false:null)]))
 return act(async()=>{await mutate(update?'put':'post',e.url+(e.id&&e.kind!=='progress'?'/'+e.id:''),body)},'Зміни збережено',()=>editor.value=null)}
function go(id){selected.value=id;router.push('/projects/'+id)}
function transition(next){act(()=>mutate('post','/projects/'+project.value.id+'/status/'+next),'Стан проєкту оновлено')}
async function showHistory(t){try{history.value=await data('/projects/'+t.project_id+'/tasks/'+t.id+'/history')}catch(e){fail(e)}}
function remove(t){if(confirm('Видалити завдання з чернетки?'))act(()=>mutate('delete','/projects/'+t.project_id+'/tasks/'+t.id),'Завдання видалено')}
function openTask(kind,t){edit(kind,t,projects.value.find(p=>p.id===t.project_id))}
let serial=0
async function getReport(){const key=++serial;report.value=null;if(page.value!=='reports'||!project.value)return;try{const r=await data('/projects/'+project.value.id+'/reports/'+reportType.value+'?search='+encodeURIComponent(term.value));if(key===serial)report.value=r}catch(e){fail(e)}}
watch([page,project,reportType,term],getReport)
watch(page,()=>{notice.value='';error.value='';history.value=null;refreshEmployee()})
const isDetail=computed(()=>page.value==='projects'&&route.params.id)
const taskProject=ref('')
const visibleTasks=computed(()=>isDetail.value?project.value?.tasks||[]:tasks.value.filter(t=>taskProject.value===''||t.project_id===taskProject.value))
const taskDrafts=computed(()=>projects.value.filter(p=>p.status==='PLANNED'&&!p.baseline_approved_at))
const draftForTask=computed(()=>taskDrafts.value.find(p=>p.id===(isDetail.value?project.value?.id:taskProject.value)))
function createTask(){
 if(draftForTask.value){edit('task',{},draftForTask.value);return}
 if(!taskDrafts.value.length)return
 error.value=''
 editor.value={
  kind:'taskProject',
  title:'Оберіть проєкт для завдання',
  submitLabel:'Далі',
  fields:[{key:'projectId',label:'Проєкт',required:true,options:taskDrafts.value.map(p=>[p.id,p.name])}],
  initial:{projectId:taskDrafts.value[0].id}
 }
}
</script>
<template><main v-if="!ready" class="login">Завантаження…</main><main v-else-if="!me" class="login"><form @submit.prevent="signin"><h1>Управління проєктами</h1><h2>Вхід до системи</h2><label>Логін<input v-model="login" required autocomplete="username"></label><label>Пароль<input type="password" v-model="password" required autocomplete="current-password"></label><p role="alert" v-if="error">{{error}}</p><button class="primary" :disabled="busy">Увійти</button></form></main>
<div v-else class="shell" :class="{compact}"><aside><strong>{{compact?'УП':'Управління проєктами'}}</strong><nav><router-link v-for="n in menu" :to="'/'+n[0]" :title="n[1]" :aria-label="n[1]" :class="{active:page===n[0]}"><i :class="'bi bi-'+n[2]"></i><span>{{n[1]}}</span></router-link></nav><button @click="toggle" :title="compact?'Розгорнути меню':'Згорнути меню'"><i class="bi bi-layout-sidebar"></i><span>Згорнути меню</span></button></aside>
<header><div>Робочий простір / {{title}}</div><div>{{me.name}} | {{fmt(me.role)}} <button @click="signout">Вийти</button></div></header><main class="work"><h1>{{isDetail?project?.name||title:title}}</h1><p role="alert" v-if="error&&!editor">{{error}}</p><p role="status" v-if="notice">{{notice}}</p>
<template v-if="!menu.some(n=>n[0]===page)"><p>Недостатньо прав доступу</p></template>
<EmployeeSpace v-else-if="me.role==='EMPLOYEE'" :projects="projects" :page="page" @update="openTask('progress',$event)" @history="showHistory($event)"/>
<template v-else-if="page==='home'"><div class="metrics"><article v-for="[label,value] in counts"><span>{{label}}</span><strong>{{value}}</strong></article></div>
<section v-if="admin" class="panel"><h2>Облікові записи за ролями</h2><p v-for="r in ['ADMIN','MANAGER','EMPLOYEE']">{{fmt(r)}} | {{users.filter(u=>u.role===r).length}}</p></section>
<template v-else-if="manager"><section class="panel"><h2>Плановий та фактичний прогрес</h2><ChartView :names="projects.map(p=>p.name)" :planned="projects.map(p=>p.progress.planned)" :actual="projects.map(p=>p.progress.actual)"/></section><h2>Проєкти за статусами</h2><div class="tools"><span v-for="s in ['PLANNED','IN_PROGRESS','PAUSED','COMPLETED','CANCELLED']">{{fmt(s)}} | {{projects.filter(p=>p.status===s).length}}</span></div><DataTable :rows="projects" :cols="projectsCols"><template #actions="{row}"><button @click="go(row.id)">Відкрити</button></template></DataTable><h2>Актуальні рекомендації</h2><DataTable :rows="advice" :cols="adviceCols"/></template><DataTable v-else :rows="[...tasks].sort((a,b)=>a.forecast_start.localeCompare(b.forecast_start))" :cols="taskCols" filter="status"/></template>
<template v-else-if="page==='employees'||page==='admin'"><DataTable v-if="page==='employees'" :rows="staff.map(e=>({...e,availability:!e.active?'Неактивний':Number(e.daily_work_hours)===0?'Недоступний':'Активний'}))" :cols="[['full_name','ПІБ'],['position','Посада'],['specialization','Спеціалізація'],['email','Електронна пошта'],['daily_work_hours','Годин/день'],['availability','Статус'],...(manager?[['freeHours','Вільно за 5 робочих днів, год']]:[])]" filter="availability"><template #tools v-if="admin"><button class="primary" @click="edit('employee')">Додати працівника</button></template><template #actions="{row}" v-if="admin"><button @click="edit('employee',row)">Редагувати</button></template></DataTable>
<DataTable v-else :rows="users" :cols="[['username','Логін'],['full_name','Працівник'],['role','Роль'],['enabled','Увімкнено']]" filter="role"><template #tools><button class="primary" @click="edit('user')">Створити обліковий запис</button></template><template #actions="{row}"><button @click="edit('user',row)">Редагувати</button></template></DataTable></template>
<template v-else-if="page==='projects'&&!isDetail"><DataTable :rows="projects" :cols="projectsCols" filter="status"><template #tools v-if="manager"><button class="primary" @click="edit('project')">Створити проєкт</button></template><template #actions="{row}"><button @click="go(row.id)">Відкрити</button></template></DataTable></template>
<template v-else><label v-if="!isDetail&&page!=='tasks'">Проєкт<select aria-label="Проєкт" v-model="selected"><option v-for="p in projects" :value="p.id">{{p.name}}</option></select></label>
<template v-if="isDetail&&project"><section class="panel"><p>{{project.description?.replace(/^\[SHOWCASE-V1:\d+\]\s*/, '')}}</p><dl><template v-for="[k,l] in projectsCols.slice(1)"><dt>{{l}}</dt><dd>{{fmt(project[k])}}</dd></template><dt>Команда</dt><dd>{{project.team.map(m=>m.full_name).join(', ')||'—'}}</dd><dt>Початок / прогноз завершення</dt><dd>{{fmt(project.start_date)}} / {{fmt(project.finish)}}</dd><dt>Прогрес</dt><dd>{{fmt(project.progress.actual)}}%</dd><template v-if="manager"><dt>Ризик</dt><dd>{{project.risk?.level||'Оцінювання неактивне'}}</dd></template></dl>
<div class="tools" v-if="manager&&!['CANCELLED','COMPLETED'].includes(project.status)"><button @click="edit('project',project)">Редагувати проєкт</button><button v-if="project.status==='PLANNED'" @click="transition('IN_PROGRESS')">Затвердити план</button><button v-if="project.status==='IN_PROGRESS'" @click="transition('PAUSED')">Призупинити</button><button v-if="project.status==='PAUSED'" @click="transition('IN_PROGRESS')">Відновити</button><button v-if="project.status==='IN_PROGRESS'&&project.tasks.length&&project.tasks.every(t=>t.status==='DONE')" @click="transition('COMPLETED')">Завершити проєкт</button><button @click="transition('CANCELLED')">Скасувати проєкт</button></div></section></template>
<template v-if="page==='tasks'||isDetail"><label v-if="!isDetail">Проєкт<select v-model="taskProject" aria-label="Фільтр проєкту"><option value="">Усі проєкти</option><option v-for="p in projects" :value="p.id">{{p.name}}</option></select></label><DataTable :rows="visibleTasks" :cols="isDetail?taskCols.filter(c=>c[0]!=='projectName'):taskCols" filter="status"><template #tools v-if="manager&&(!isDetail||draftForTask)"><button class="primary" :disabled="!taskDrafts.length" @click="createTask">Створити завдання</button></template><template #actions="{row}"><button title="Історія" @click="showHistory(row)"><i class="bi bi-clock-history"></i></button><template v-for="p in projects.filter(p=>p.id===row.project_id)"><button v-if="manager&&['PLANNED','IN_PROGRESS','PAUSED'].includes(p.status)&&row.status==='TODO'" title="Редагувати" @click="openTask('task',row)"><i class="bi bi-pencil"></i></button><button v-if="p.status==='IN_PROGRESS'&&(manager||row.status!=='DONE')" title="Оновити виконання" @click="openTask('progress',row)"><i class="bi bi-check2-square"></i></button><button v-if="manager&&p.status==='PLANNED'" title="Видалити" @click="remove(row)"><i class="bi bi-trash"></i></button></template></template></DataTable></template>
<template v-else-if="!project"><p>Доступних проєктів немає.</p></template>
<Calendar v-else-if="page==='planning'" :tasks="project.calendar" :deadline="project.deadline" :today="project.today" :duration="project.duration" :approved="!!project.baseline_approved_at"/>
<template v-else-if="page==='analytics'"><section class="panel"><h2>Індекс календарного ризику</h2><div v-if="project.risk" class="risk-score"><strong>{{fmt(project.risk.index)}} <small>зі 100 балів</small></strong><span :data-level="project.risk.level">{{project.risk.level}}</span></div><p v-else>Недостатньо даних або активне оцінювання завершено.</p><table v-if="project.risk"><thead><tr><th>Критерій</th><th>Значення</th><th>Вага</th><th>Внесок у бали</th></tr></thead><tbody><tr v-for="[k,l,w] in [['d','Порушення дедлайну',0.5396],['c','Прострочені початкові критичні завдання',0.2970],['p','Відставання прогресу',0.1634]]"><td>{{l}}</td><td>{{fmt(project.risk[k])}}</td><td>{{w.toLocaleString('uk-UA',{minimumFractionDigits:4})}}</td><td>{{fmt(project.risk[k]*w*100)}}</td></tr></tbody></table><p>Плановий прогрес: {{fmt(project.progress.planned)}}%<br>Фактичний прогрес: {{fmt(project.progress.actual)}}%<br>Відставання: {{fmt(project.progress.lag)}} відсоткових пунктів</p><p>Прогнозоване запізнення: {{project.lateDays}} робочих днів</p></section><h2>Критичні та прострочені роботи</h2><DataTable :rows="project.tasks.filter(t=>t.critical||t.overdue)" :cols="[['name','Робота'],['critical','Критична'],['overdue','Прострочена']]"/><h2>Завантаженість на 5 днів</h2><p v-if="project.team.some(m=>m.load.capacity===0)">Якщо працівник недоступний, усі призначені години враховано як перевантаження.</p><DataTable :rows="project.team.map(m=>({...m,...m.load}))" :cols="[['full_name','Працівник'],['hours','Робота, год'],['capacity','Доступно, год'],['excess','Перевантаження, год']]"/><h2>Рекомендації</h2><DataTable :rows="project.advice" :cols="adviceCols"/></template>
<section v-else-if="page==='reports'" class="panel"><div class="tools"><select v-model="reportType" aria-label="Вид звіту"><option value="status">Стан виконання проєкту</option><option value="risk">Календарні відхилення та ризики</option><option value="work">Завдання та завантаженість</option></select><input v-model="term" placeholder="Фільтр звіту"><a class="primary" :href="'/api/projects/'+project.id+'/reports/'+reportType+'/xlsx?search='+encodeURIComponent(term)">Експорт XLSX</a></div><table v-if="report"><thead><tr><th v-for="h in report.headers">{{h}}</th></tr></thead><tbody><tr v-for="r in report.rows"><td v-for="(v,i) in r">{{v!=null&&['Прогрес','Завантаженість'].includes(report.headers[i])?fmt(v*100)+'%':fmt(v)}}</td></tr></tbody></table><p v-if="report&&!report.rows.length">Немає рядків для вибраного фільтра.</p></section></template></main>
<footer>ІС управління проєктами</footer><Editor v-if="editor" :key="editor.kind" v-bind="editor" :busy="busy" :error="error" @close="editor=null;error=''" @save="save"/><div v-if="history" class="overlay"><section class="dialog"><h2>Історія завдання</h2><DataTable :rows="history" :cols="[['changed_at','Дата'],['username','Користувач'],['field_name','Поле'],['old_value','Було'],['new_value','Стало']]"/><button @click="history=null">Закрити</button></section></div></div></template>
