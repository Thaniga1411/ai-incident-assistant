create table users (
    id            bigint auto_increment primary key,
    full_name     varchar(100) not null,
    email         varchar(150) not null unique,
    password_hash varchar(100) not null,
    role          varchar(20)  not null
);

create table incidents (
    id                 bigint auto_increment primary key,
    version            bigint        not null,
    title              varchar(150)  not null,
    description        varchar(3000) not null,
    reporter_id        bigint        not null,
    reporter_name      varchar(100)  not null,
    status             varchar(20)   not null,
    created_at         datetime(6)   not null,
    suggested_category varchar(20)   null,
    suggested_priority varchar(20)   null,
    suggestion_reason  varchar(600)  null,
    suggested_steps    varchar(2000) null,
    suggestion_source  varchar(20)   null,
    category           varchar(20)   null,
    priority           varchar(20)   null,
    engineer_name      varchar(100)  null,
    due_at             datetime(6)   null,
    resolution         varchar(2000) null,
    resolved_at        datetime(6)   null,
    constraint fk_incident_reporter foreign key (reporter_id) references users (id)
);
create index idx_incidents_status on incidents (status);
