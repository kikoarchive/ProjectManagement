<script setup>
import {ref,computed,watch} from 'vue'
import {fmt} from './ui'
import DataTable from './DataTable.vue'
import TaskSchedule from './TaskSchedule.vue'
const props=defineProps({projects:Array,page:String})
const emit=defineEmits(['update','history'])
const view=ref(localStorage.getItem('pm-task-view')==='board'?'board':'table'),projectFilter=ref(''),priority=ref(''),query=ref(''),due=ref(''),grouped=ref(localStorage.getItem('pm-task-grouped')==='true'),period=ref('month'),cursor=ref(new Date()),detail=ref(null)
watch(view,value=>localStorage.setItem('pm-task-view',value))
watch(grouped,value=>localStorage.setItem('pm-task-grouped',String(value)))
const statuses=['TODO','IN_PROGRESS','DONE']
const color=id=>['#397b88','#805ca0','#377d54','#a36d21','#a34b58','#4663a0'][Number(id)%6]
const tasks=computed(()=>props.projects.flatMap(p=>p.tasks.map(t=>({...t,projectName:p.name,projectStatus:p.status}))))
watch(tasks,visible=>{
 if(detail.value)detail.value=visible.find(t=>t.id===detail.value.id)||null
})
const filtered=computed(()=>tasks.value.filter(t=>(!projectFilter.value||t.project_id===projectFilter.value)&&(!priority.value||t.priority===priority.value)&&t.name.toLowerCase().includes(query.value.toLowerCase())&&(!due.value||(t.forecast_finish&&t.forecast_finish<=due.value))))
const groups=computed(()=>grouped.value?props.projects.map(p=>({name:p.name,tasks:filtered.value.filter(t=>t.project_id===p.id)})).filter(g=>g.tasks.length):[{name:'',tasks:filtered.value}])
function boardColumn(task){
 return task.overdue && task.status!=='DONE' ? 'overdue' : task.status
}
const boards=computed(()=>groups.value.map(group=>({
 name:group.name,
 tasks:group.tasks,
 columns:[...statuses,'overdue'].map(key=>({
  key,label:key==='overdue'?'Прострочено':fmt(key),
  tasks:group.tasks.filter(task=>boardColumn(task)===key)
 }))
})))
const today=computed(()=>props.projects[0]?.today||new Date().toLocaleDateString('en-CA'))
const cols=[['name','Завдання'],['projectName','Проєкт'],['priority','Пріоритет'],['status','Статус'],['progress','Прогрес, %'],['planned_finish_date','Планове завершення'],['forecast_finish','Прогноз завершення'],['remaining_duration','Залишкова тривалість, дні'],['remaining_effort_hours','Залишкова трудомісткість, год'],['overdue','Прострочено']]
function dates(t){return t.status==='DONE'?[t.actual_start_date,t.actual_finish_date]:[t.forecast_start,t.forecast_finish]}
const unscheduled=computed(()=>filtered.value.filter(t=>dates(t).some(d=>!d)))
function iso(d){return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0')}
const days=computed(()=>{
 const d=new Date(cursor.value.getFullYear(),cursor.value.getMonth(),period.value==='month'?1:cursor.value.getDate())
 d.setDate(d.getDate()-(d.getDay()+6)%7)
 return Array.from({length:period.value==='month'?42:7},(_,i)=>{const date=new Date(d);date.setDate(date.getDate()+i);return {date,key:iso(date)}})
})
function move(direction){const d=new Date(cursor.value);if(period.value==='month'){d.setDate(1);d.setMonth(d.getMonth()+direction)}else d.setDate(d.getDate()+direction*7);cursor.value=d}
function entries(key){return filtered.value.filter(t=>{const [a,b]=dates(t);return a&&b&&a<=key&&b>=key})}
function update(t,status=t.status){
 if(!t.canUpdateExecution)return
 detail.value=null
 emit('update',{...t,status,progress:status==='DONE'?100:status==='TODO'?0:t.progress,remaining_duration:status==='DONE'?0:t.remaining_duration,remaining_effort_hours:status==='DONE'?0:t.remaining_effort_hours})
}
function drop(event,status,groupTasks){const t=groupTasks.find(t=>String(t.id)===event.dataTransfer.getData('text/plain'));if(statuses.includes(status)&&t&&!t.overdue&&t.status!==status)update(t,status)}
</script>
<template>
<template v-if="page==='home'">
<div class="metrics"><article><span>Активні проєкти</span><strong>{{projects.filter(p=>p.status==='IN_PROGRESS').length}}</strong></article><article v-for="s in [...statuses,'overdue']" :data-lane="s"><span>{{s==='overdue'?'Прострочені':fmt(s)}}</span><strong>{{tasks.filter(t=>boardColumn(t)===s).length}}</strong></article></div>
<h2>Найближчі строки</h2><DataTable :rows="tasks.filter(t=>t.status!=='DONE'&&t.forecast_finish).sort((a,b)=>a.forecast_finish.localeCompare(b.forecast_finish)).slice(0,8)" :cols="cols"><template #actions="{row}"><button @click="detail=row">Відкрити</button></template></DataTable>
</template>
<template v-else>
<div class="tools">
<label>Проєкт<select v-model="projectFilter"><option value="">Усі проєкти</option><option v-for="p in projects" :value="p.id">{{p.name}}</option></select></label>
<label>Пріоритет<select v-model="priority"><option value="">Усі пріоритети</option><option v-for="s in ['LOW','MEDIUM','HIGH','URGENT']" :value="s">{{fmt(s)}}</option></select></label>
<label>Назва завдання<input v-model="query" type="search"></label><label>Строк до<input v-model="due" type="date"></label>
</div>
<template v-if="page==='tasks'">
<div class="tools"><button @click="view='table'" :aria-pressed="view==='table'">Таблиця</button><button @click="view='board'" :aria-pressed="view==='board'">Канбан</button><label v-if="view==='board'" class="board-group-toggle"><input type="checkbox" v-model="grouped"><span>Групувати за проєктами</span></label></div>
<DataTable v-if="view==='table'" :rows="filtered" :cols="cols"><template #actions="{row}"><button @click="detail=row">Відкрити</button><button title="Історія" @click="emit('history',row)">Історія</button><button v-if="row.status!=='DONE'&&row.projectStatus==='IN_PROGRESS'" title="Оновити виконання" :disabled="!row.canUpdateExecution" @click="update(row)">Оновити виконання</button></template></DataTable>
<template v-else><section v-for="g in boards"><h2 v-if="g.name">{{g.name}}</h2><div class="kanban"><section v-for="column in g.columns" :key="column.key" :data-lane="column.key"
 @dragover="column.key!=='overdue' && $event.preventDefault()" @drop.prevent="drop($event,column.key,g.tasks)">
 <h2>{{column.label}} <span class="lane-count">{{column.tasks.length}}</span></h2>
 <article v-for="t in column.tasks" :key="t.id" class="task-card" :draggable="!t.overdue&&!!t.canUpdateExecution" @dragstart="$event.dataTransfer.setData('text/plain',t.id)">
<strong>{{t.name}}</strong>
<p :style="{color:color(t.project_id)}">■ {{t.projectName}}</p>
<span :class="'badge-value '+t.priority">{{fmt(t.priority)}}</span>
<div class="card-progress"><progress :value="t.progress" max="100" aria-label="Прогрес виконання"></progress><span>{{fmt(t.progress)}}%</span></div>
<p>Плановий строк · {{fmt(t.planned_finish_date)}}</p>
<button v-if="t.canUpdateExecution" @click="update(t)">Оновити виконання</button></article></section></div></section></template>
</template>
<template v-else-if="page==='calendar'">
<div class="tools"><button @click="move(-1)" aria-label="Попередній період">←</button><button @click="cursor=new Date(today+'T12:00:00')">Сьогодні</button><button @click="move(1)" aria-label="Наступний період">→</button><strong>{{cursor.toLocaleDateString('uk-UA',{month:'long',year:'numeric'})}}</strong><label>Вигляд<select v-model="period"><option value="month">Місяць</option><option value="week">Тиждень</option></select></label></div>
<div class="scroll"><div class="personal-calendar"><strong v-for="d in ['Пн','Вт','Ср','Чт','Пт','Сб','Нд']">{{d}}</strong><section v-for="d in days" :class="{weekend:[0,6].includes(d.date.getDay()),today:d.key===today}"><time :datetime="d.key">{{d.date.getDate()}}</time><button v-for="t in entries(d.key)" class="calendar-task" :style="{borderLeft:'4px solid '+color(t.project_id)}" @click="detail=t">{{t.name}}<small>{{fmt(t.priority)}}<strong v-if="t.overdue" class="overdue"> | Прострочено</strong></small></button></section></div></div>
<section v-if="unscheduled.length" class="panel"><h2>Незаплановані завдання</h2><button v-for="t in unscheduled" @click="detail=t">{{t.name}}</button></section>
</template></template>
<div v-if="detail" class="overlay"><section class="dialog"><h2>{{detail.name}}</h2><p>{{detail.description}}</p><p>{{detail.projectName}} | {{fmt(detail.priority)}} | {{fmt(detail.status)}}</p><p>Прогрес {{fmt(detail.progress)}}%</p><TaskSchedule :task="detail"/><div class="tools"><button @click="detail=null">Закрити</button><button v-if="detail.status!=='DONE'&&detail.projectStatus==='IN_PROGRESS'" :disabled="!detail.canUpdateExecution" @click="update(detail)">Оновити виконання</button></div></section></div>
</template>
