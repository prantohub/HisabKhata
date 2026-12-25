/* Hisab Khata service worker: always loads the newest version from the server.
   The saved copy is used only when the device is offline. */
var CACHE='hk-shell-v20261207';
self.addEventListener('install',function(e){self.skipWaiting()});
self.addEventListener('activate',function(e){
  e.waitUntil(caches.keys().then(function(ks){return Promise.all(ks.filter(function(k){return k!==CACHE}).map(function(k){return caches.delete(k)}))}).then(function(){return self.clients.claim()}));
});
self.addEventListener('fetch',function(e){
  var r=e.request,u=new URL(r.url);
  if(r.method!=='GET'||u.origin!==location.origin||/api\.php|lx-man\.webp/i.test(u.pathname))return;
  e.respondWith(fetch(r,{cache:'no-store'}).then(function(res){
    if(res&&res.ok&&(r.mode==='navigate'||/\.html?$|\/$/.test(u.pathname))){var cp=res.clone();caches.open(CACHE).then(function(c){c.put(u.pathname,cp)})}
    return res;
  }).catch(function(){return caches.match(u.pathname).then(function(m){return m||caches.match('index.html')||Response.error()})}));
});
