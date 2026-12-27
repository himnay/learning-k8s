-- "order" is a reserved word in SQL. product_id has no foreign key: the products belong to another service.
create table customer_order (
    id         bigint generated always as identity primary key,
    product_id bigint      not null,
    quantity   integer     not null check (quantity > 0),
    created_at timestamptz not null default now()
);

insert into customer_order (product_id, quantity)
values (1, 2),
       (2, 1),
       (1, 5);
