# Analitik financial data import

The authenticated endpoint is `POST /api/data/import?companyId=<id>`.
Send a `multipart/form-data` request with the file field named `file`.

Supported file types: CSV, XLSX, XLS, and text-based PDF. Maximum upload size: 20 MB.

CSV and Excel files must contain a header row with these columns (English or Ukrainian aliases are accepted):

- Date / Дата — `dd.MM.yyyy`, `yyyy-MM-dd`, or `dd/MM/yyyy`.
- Description / Опис / Призначення.
- Amount / Сума — positive number; comma or dot decimal separators are accepted.
- Type / Тип — `INCOME` / `EXPENSE`, or `ДОХІД` / `ВИТРАТА`.
- Currency / Валюта — `UAH`, `USD`, or `EUR` (symbols are also accepted).
- Category / Категорія — currently `RENT`, `SALARY`, or `MARKETING` (Ukrainian equivalents are accepted).

Example CSV header:

`date,description,amount,type,currency,category`

The import runs extraction, transformation, validation, duplicate detection, and persistence through the existing ETL services. The original upload is a temporary file and is deleted after processing; successfully imported transaction rows remain in PostgreSQL.

PDF support currently requires selectable text with a header row and financial rows separated by a pipe (`|`), semicolon (`;`), or tab. Scanned/image-only PDFs require OCR and are rejected with an explanatory error rather than silently imported incorrectly.
