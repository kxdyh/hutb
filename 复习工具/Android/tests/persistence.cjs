'use strict';
const fs=require('fs'), path=require('path'), vm=require('vm'), assert=require('assert');
const folder=path.join(__dirname,'..','private-assets');
const contents=Object.fromEntries(['papers.js','banks.js','mobile.js'].map(n=>[n,fs.readFileSync(path.join(folder,n),'utf8')]));
const storage=new Map();
const checks=[];
function check(name,fn){try{fn();checks.push({name,pass:true})}catch(e){checks.push({name,pass:false,error:String(e)});}}
function boot(){
 const listeners={};
 const c={window:null,localStorage:{getItem:k=>storage.get(k)||null,setItem:(k,v)=>storage.set(k,v)},alert:()=>{},confirm:()=>true,scrollTo:()=>{},console};
 const app={className:'',innerHTML:''}, nav={classList:{toggle(){},remove(){}},querySelectorAll:()=>[]};
 c.document={getElementById:s=>s==='app'?app:nav,querySelector:()=>null,addEventListener:(e,fn)=>listeners[e]=fn};
 c.window=c; vm.createContext(c);
 for(const [file,src] of Object.entries(contents))vm.runInContext(src,c,{filename:file});
 return {c,qa:c.__mobileQA,click(d){const el={dataset:d,disabled:false};listeners.click({target:{tagName:'BUTTON',closest:()=>el}})}}
}
const first=boot();
const item=first.qa.all.find(x=>x.q.type==='single'&&x.q.answerStatus==='source-provided'&&x.q.autoGradeAllowed&&x.q.options.some(o=>o.key===x.q.answer[0]));
first.qa.begin([item],'practice','离线测试');
first.click({option:item.q.answer[0]});first.click({action:'submit'});first.click({action:'favorite'});first.click({action:'exit'});
check('write actual app progress and favorite to storage',()=>{const saved=JSON.parse(storage.get('hutb.papers.v1'));assert(saved.answers[item.q.id].last===true);assert(saved.fav[item.q.id]);assert.equal(saved.round.ids[0],item.q.id)});
const second=boot();
check('read restored progress and favorite after independent startup',()=>{assert(second.qa.state.answers[item.q.id].last===true);assert(second.qa.state.fav[item.q.id])});
second.click({action:'resume'});
check('restore previous exact practice round and answer',()=>{assert.equal(second.qa.round.ids[0],item.q.id);assert(second.qa.round.results[item.q.id].correct===true)});
check('frozen data counts',()=>{assert.equal(second.qa.all.length,6314);assert.equal(second.c.PAPERS.length,130)});
const raw=JSON.stringify(checks);
fs.writeFileSync(path.join(__dirname,'persistence-result.json'),raw,'utf8');
console.log(raw);
if(checks.some(x=>!x.pass))process.exitCode=1;