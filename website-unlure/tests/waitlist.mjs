import assert from 'node:assert/strict';
import worker from '../src/index.js';
const env = { TURNSTILE_SECRET: 'test', DB: { prepare() { throw Error('unexpected DB access'); } } };
const call = (path, data) => worker.fetch(new Request('https://unlure.app/api/'+path,
  data ? {method:'POST', body:JSON.stringify(data)} : {}), env, {});
const data = {email:'test@example.com',platform:'android', consent:'yes'};
assert.equal((await call('join',data)).status,403);
data.token = 'test';
let verdict = {success:true,action:'waitlist',hostname:'other.example'};
globalThis.fetch = async url => Response.json(url.includes('siteverify') ? verdict : {Status:3});
assert.equal((await call('join',data)).status,403);
verdict.hostname='unlure.app';
assert.equal((await call('join',data)).status,400);
assert.equal((await call('confirm?t='+'a'.repeat(32))).status,200);
assert.equal((await call('engaged',{})).status,403);
env.DB.prepare = () => ({bind(){return this},first:async()=>({id:1,ref_code:'abcdef',n:1})});
globalThis.fetch = async url => Response.json(url.includes('siteverify') ? verdict : {Status:0,Answer:[{type:15,data:'10 mail.example.com.'}]});
assert.equal((await (await call('join',data)).json()).ok,true);
