const BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000/api/v1'
let token = localStorage.getItem('trustdesk_token') || ''
export function setToken(value:string){token=value;localStorage.setItem('trustdesk_token',value)}
export function clearToken(){token='';localStorage.removeItem('trustdesk_token')}
export async function api<T>(path:string, options:RequestInit={}):Promise<T>{
 const headers = new Headers(options.headers)
 headers.set('Content-Type','application/json')
 if(token) headers.set('Authorization',`Bearer ${token}`)
 const res=await fetch(`${BASE}${path}`,{...options,headers})
 if(!res.ok){const body=await res.json().catch(()=>({detail:res.statusText}));throw new Error(body.detail||'Request failed')}
 return res.status===204 ? undefined as T : res.json()
}
