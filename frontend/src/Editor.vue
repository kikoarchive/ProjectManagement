<script setup>
import {ref,watch} from 'vue'
const props=defineProps({title:String,submitLabel:String,fields:Array,initial:Object,busy:Boolean,error:String})
const emit=defineEmits(['save','close'])
const data=ref({...props.initial})
watch(()=>data.value.status,status=>{
 if(!props.fields.some(f=>f.key==='remainingDuration'))return
 if(status==='DONE')Object.assign(data.value,{progress:100,remainingDuration:0,remainingEffort:0})
 else {if(status==='TODO')data.value.progress=0;else if(data.value.progress===100)data.value.progress=0
 data.value.remainingDuration=Math.max(1,Number(data.value.remainingDuration))}
})
</script>
<template><div class="overlay"><form class="dialog" @submit.prevent="emit('save',data)"><h2>{{title}}</h2><label v-for="f in fields" :key="f.key">{{f.label}}
<select :aria-label="f.label" v-if="f.options" v-model="data[f.key]" :multiple="f.multi" :required="f.required"><option v-if="!f.multi&&!f.required" :value="null">Не призначено</option><option v-for="o in f.options" :value="o[0]">{{o[1]}}</option></select>
<textarea v-else-if="f.type==='textarea'" v-model="data[f.key]"></textarea>
<input v-else-if="f.type==='checkbox'" type="checkbox" v-model="data[f.key]">
<input v-else :type="f.type||'text'" v-model="data[f.key]" :required="f.required" :disabled="f.disabled" :step="f.step" :min="f.min" :max="f.max"></label><p role="alert" v-if="error">{{error}}</p><div class="tools"><button type="button" @click="emit('close')">Скасувати</button><button class="primary" :disabled="busy">{{submitLabel || 'Зберегти'}}</button></div></form></div></template>
