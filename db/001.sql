begin;
create table projects (
 owner text not null,id uuid not null,revision integer not null default 1,
 data jsonb not null,updated timestamptz not null default now(),primary key(owner,id)
);
create function save_project(who text, doc jsonb) returns integer language plpgsql as $$
declare r integer;
begin
 if (doc->>'remote')::int=0 then
 insert into projects(owner,id,data) values(who,(doc->>'id')::uuid,doc)
 on conflict do nothing returning revision into r;
 else
 update projects set revision=revision+1,data=doc,updated=now()
 where owner=who and id=(doc->>'id')::uuid and revision=(doc->>'remote')::int returning revision into r;
 end if;
 return r;
end $$;

create table wallets(owner text primary key, balance integer not null check(balance>=0));
create table ledger(
 owner text references wallets,task uuid,kind text check(kind in ('grant','reserve','refund','purchase')),
 delta integer not null,created timestamptz default now(),primary key(owner,task,kind)
);
create table tasks(
 owner text,task uuid,digest text not null,units integer not null check(units>0),status text default 'pending',
 result jsonb,cost numeric,created timestamptz default now(),primary key(owner,task)
);
create function post_credit(who text,k uuid,reason text,amount integer) returns boolean language plpgsql as $$
begin
 insert into wallets values(who,0) on conflict do nothing;
 insert into ledger(owner,task,kind,delta) values(who,k,reason,amount) on conflict do nothing;
 if not found then return false; end if;
 update wallets set balance=balance+amount where owner=who;
 return true;
end $$;
create function reserve(who text,k uuid,hash text,n integer) returns text language plpgsql as $$
begin
 insert into tasks(owner,task,digest,units) values(who,k,hash,n) on conflict do nothing;
 if not found then return (select case when digest=hash then status else 'conflict' end from tasks where owner=who and task=k); end if;
 if not post_credit(who,k,'reserve',-n) then raise exception 'invalid reservation'; end if;
 return 'new';
end $$;
create function finish(who text,k uuid,output jsonb,usd numeric) returns boolean language plpgsql as $$
declare n int;
begin
 update tasks set status=case when output is null then 'failed' else 'done' end,result=output,cost=usd
 where owner=who and task=k and status='pending' returning units into n;
 if not found then return false; end if;
 if output is null then perform post_credit(who,k,'refund',n); end if;
 return true;
end $$;
create table limits(owner text primary key, bucket bigint, hits int);
revoke all on projects,wallets,ledger,tasks,limits from public;
revoke execute on function save_project(text,jsonb),post_credit(text,uuid,text,integer),reserve(text,uuid,text,integer),finish(text,uuid,jsonb,numeric) from public;
commit;
