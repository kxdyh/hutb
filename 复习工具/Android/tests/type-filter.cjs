'use strict';
const fs=require('fs'), path=require('path'), vm=require('vm'), assert=require('assert');
const dir=path.join(__dirname,'..','private-assets');
const contents=Object.fromEntries(['papers.js','banks.js','mobile.js'].map(n=>[n,fs.readFileSync(path.join(dir,n),'utf8')]));
const storage=new Map(), listeners={};
const app={className:'',innerHTML:''}, nav={classList:{toggle(){},remove(){}},querySelectorAll:()=>[]};
const c={window:null,localStorage:{getItem:k=>storage.get(k)||null,setItem:(k,v)=>storage.set(k,v)},alert:()=>{},confirm:()=>true,scrollTo:()=>{},console};
c.document={getElementById:s=>s==='app'?app:s==='limit'?{value:''}:nav,querySelector:()=>null,addEventListener:(e,fn)=>listeners[e]=fn};c.window=c;
vm.createContext(c);for(const [file,s] of Object.entries(contents))vm.runInContext(s,c,{filename:file});
const qa=c.__mobileQA;function click(d){listeners.click({target:{tagName:'BUTTON',closest:()=>({dataset:d,disabled:false})}})}
const results=[];function check(name,fn){try{fn();results.push({name,pass:true})}catch(e){results.push({name,pass:false,error:String(e)})}}
function isObj(q){return qa.objectiveType(q)}
const bank=qa.B.find(b=>b.questions.some(isObj)&&b.questions.some(q=>!isObj(q)));
check('all explicit and alias objective types',()=>{for(const x of ['single','multiple','judge','单选题','多项选择题','判断题'])assert(isObj({type:x}));for(const x of ['blank','short','计算题','论述题','编程题'])assert(!isObj({type:x}));});
click({bank:bank.id});check('course macro labels shown plus single-type controls',()=>{assert(app.innerHTML.includes('客观题')&&app.innerHTML.includes('主观题')&&app.innerHTML.includes('单选'));});
click({mode:'objective'});click({action:'ordered'});
check('course objective round contains only objective source questions',()=>{const r=qa.round;assert(r.ids.length===bank.questions.filter(isObj).length);assert(r.ids.every(id=>isObj(qa.byId.get(id).q)));});
c.mobileBack();click({mode:'subjective'});click({action:'ordered'});
check('course subjective has only subjective and no source type mutation',()=>{const r=qa.round;assert(r.ids.length===bank.questions.filter(q=>!isObj(q)).length);assert(r.ids.every(id=>!isObj(qa.byId.get(id).q)));});
c.mobileBack();const one=c.PAPERS.find(p=>{const qs=qa.all.filter(x=>x.q.paperId===p.paperId);return qs.some(x=>isObj(x.q))&&qs.some(x=>!isObj(x.q))});
click({paper:one.paperId});check('original paper filters displayed',()=>assert(app.innerHTML.includes('客观题')&&app.innerHTML.includes('主观题')));
click({papermode:'objective'});click({action:'practicePaper'});check('objective filter intersects correct original paper',()=>{assert(qa.round.ids.length>0);assert(qa.round.ids.every(id=>{const q=qa.byId.get(id).q;return q.paperId===one.paperId&&isObj(q)}));});
c.mobileBack();click({papermode:'subjective'});click({action:'practicePaper'});check('subjective filter intersects correct original paper',()=>{assert(qa.round.ids.length>0);assert(qa.round.ids.every(id=>{const q=qa.byId.get(id).q;return q.paperId===one.paperId&&!isObj(q)}));});
const obj=bank.questions.find(isObj),sub=bank.questions.find(q=>!isObj(q));
for(const q of [obj,sub]){qa.state.fav[q.id]=true;qa.state.answers[q.id]={n:1,right:0,last:false,t:1}}
for(const page of ['fav','wrong']){click({nav:page});listeners.change({target:{id:'listfilter',value:bank.name}});click({listmode:'objective'});
 check(page+' filter combines course and objective',()=>{assert(app.innerHTML.includes('data-qid="'+obj.id+'"'));assert(!app.innerHTML.includes('data-qid="'+sub.id+'"'));});
 click({listmode:'subjective'});check(page+' filter combines course and subjective',()=>{assert(!app.innerHTML.includes('data-qid="'+obj.id+'"'));assert(app.innerHTML.includes('data-qid="'+sub.id+'"'));});
 click({action:'liststart'});check(page+' filtered practice only includes subjective',()=>assert(qa.round.ids.every(id=>!isObj(qa.byId.get(id).q))));
}
const raw=JSON.stringify(results);fs.writeFileSync(path.join(__dirname,'type-filter-result.json'),raw);console.log(raw);if(results.some(x=>!x.pass))process.exitCode=1;