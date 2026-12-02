import axios from 'axios'
export const api=axios.create({baseURL:'/api'})
export async function mutate(method,url,body){
 const {data}=await api.get('/csrf')
 return (await api.request({method,url,data:body,headers:{[data.header]:data.token}})).data
}
export const labels={ADMIN:'Адміністратор',MANAGER:'Менеджер',EMPLOYEE:'Виконавець',PLANNED:'Заплановано',IN_PROGRESS:'У роботі',PAUSED:'Призупинено',COMPLETED:'Завершено',CANCELLED:'Скасовано',TODO:'До виконання',DONE:'Виконано',LOW:'Низький',MEDIUM:'Середній',HIGH:'Високий',URGENT:'Найвищий',true:'Так',false:'Ні',status:'Статус',progress:'Прогрес',employee_id:'Виконавець',remaining_duration:'Залишкова тривалість',remaining_effort_hours:'Залишкова трудомісткість'}
export function fmt(v){
 if(v==null||v==='')return '—'
 if(typeof v==='string' && /^\d{4}-\d\d-\d\d/.test(v))return v.slice(0,10).split('-').reverse().join('.')
 if(typeof v==='number')return v.toLocaleString('uk-UA',{maximumFractionDigits:2})
 return labels[v]||String(v)
}
export const nav=[
 ['home','Головна','grid-1x2-fill','AME'],['projects','Проєкти','folder2','ME'],['tasks','Завдання','list-check','ME'],['employees','Працівники','people','AM'],['planning','Планування','calendar3','M'],['analytics','Аналітика та рекомендації','graph-up','M'],['reports','Звіти','file-earmark-spreadsheet','M'],['admin','Адміністрування','gear','A']]
export const roles={ADMIN:'A',MANAGER:'M',EMPLOYEE:'E'}
