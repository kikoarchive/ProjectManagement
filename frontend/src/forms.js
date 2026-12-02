import {labels} from './ui'
const field=(key,label,opts={})=>({key,label,required:true,...opts})
const choices=s=>s.split(' ').map(v=>[v,labels[v]])
const priority=field('priority','Пріоритет',{options:choices('LOW MEDIUM HIGH URGENT')})
const num=(key,label,min=0,step=1)=>field(key,label,{type:'number',min,step})
export function form(kind,r,employees,project){
 const staff=employees.filter(e=>e.active || e.id===r.employee_id || r.team?.some(m=>m.id===e.id)).map(e=>[e.id,e.full_name])
 const team=(project?.team||[]).filter(e=>e.active).map(e=>[e.id,e.full_name])
 const locked=!!project?.baseline_approved_at
 switch(kind){
 case 'employee':return {title:'Картка працівника',url:'/employees',fields:[field('fullName','ПІБ'),field('position','Посада'),field('specialization','Спеціалізація'),field('email','Електронна пошта',{type:'email'}),field('phone','Телефон',{required:false}),num('dailyWorkHours','Годин на день',0,0.25),field('active','Активний',{type:'checkbox'})],initial:{...r,fullName:r.full_name,dailyWorkHours:r.daily_work_hours??8,active:r.active??true}}
 case 'user':return {title:'Обліковий запис',url:'/users',fields:[field('username','Логін'),field('employeeId','Працівник',{options:staff,required:false}),field('role','Роль',{options:choices('ADMIN MANAGER EMPLOYEE')}),field('password',r.id?'Новий пароль (за потреби)':'Пароль',{type:'password',required:!r.id}),field('enabled','Увімкнено',{type:'checkbox'})],initial:{...r,employeeId:r.employee_id??null,role:r.role||'EMPLOYEE',enabled:r.enabled??true}}
 case 'project':return {title:'Картка проєкту',url:'/projects',fields:[field('name','Назва'),field('description','Опис',{type:'textarea'}),field('customer','Замовник'),field('startDate','Дата початку',{type:'date',disabled:r.baseline_approved_at}),field('deadline','Дедлайн',{type:'date',disabled:r.baseline_approved_at}),priority,field('members','Команда',{options:staff,multi:true,required:false})],initial:{...r,description:r.description||'',priority:r.priority||'MEDIUM',startDate:r.start_date,members:r.team?.map(e=>e.id)||[]}}
 case 'task':return {title:'Планування завдання',url:'/projects/'+project.id+'/tasks',fields:[field('name','Назва'),field('description','Опис',{type:'textarea'}),field('employeeId','Виконавець',{options:team,required:locked}),priority,{...num('duration','Тривалість, роб. дн.',1),disabled:locked},{...num('effort','Трудомісткість, год',0,0.01),disabled:locked},field('predecessors','Попередники',{multi:true,required:false,options:project.tasks.filter(t=>t.id!==r.id).map(t=>[t.id,t.name])})],initial:{...r,description:r.description||'',employeeId:r.employee_id??null,priority:r.priority||'MEDIUM',duration:r.planned_duration??1,effort:r.planned_effort_hours??8,predecessors:r.predecessors||[]}}
 case 'progress':return {title:'Виконання завдання',url:'/projects/'+project.id+'/tasks/'+r.id+'/progress',fields:[field('status','Статус',{options:choices('TODO IN_PROGRESS DONE')}),{...num('progress','Прогрес, %'),max:100},num('remainingDuration','Залишилося робочих днів'),num('remainingEffort','Залишилося годин',0,0.01)],initial:{status:r.status,progress:r.progress,remainingDuration:r.remaining_duration,remainingEffort:r.remaining_effort_hours}}
 }
}
