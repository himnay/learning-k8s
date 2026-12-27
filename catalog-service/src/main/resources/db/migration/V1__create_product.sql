create table product (
    id    bigint generated always as identity primary key,
    name  varchar(100)   not null unique,
    price numeric(10, 2) not null check (price >= 0)
);

insert into product (name, price)
values ('Keyboard', 79.90),
       ('Monitor', 249.00),
       ('Headset', 59.50);
