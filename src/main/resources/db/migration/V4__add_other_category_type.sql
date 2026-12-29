ALTER TABLE public.categories DROP CONSTRAINT IF EXISTS categories_type_check;
ALTER TABLE public.categories
    ADD CONSTRAINT categories_type_check
    CHECK (type IN ('RENT', 'SALARY', 'MARKETING', 'OTHER'));

INSERT INTO public.categories (color, created_at, description, name, type, updated_at, company_id)
SELECT '#64748b', CURRENT_TIMESTAMP, 'Автоматична категорія для імпортованих операцій.',
       'Інше', 'OTHER', CURRENT_TIMESTAMP, c.id
FROM public.companies c
WHERE NOT EXISTS (
    SELECT 1 FROM public.categories cat
    WHERE cat.company_id = c.id AND cat.type = 'OTHER'
);
