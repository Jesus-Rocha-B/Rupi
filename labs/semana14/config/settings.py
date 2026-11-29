from pathlib import Path
BASE_DIR=Path(__file__).resolve().parent.parent
SECRET_KEY='practica-local-sin-datos-personales'
DEBUG=True
ALLOWED_HOSTS=['127.0.0.1','localhost','testserver']
INSTALLED_APPS=['rest_framework','corsheaders','catalogo','pedidos']
MIDDLEWARE=['corsheaders.middleware.CorsMiddleware']
CORS_ALLOWED_ORIGINS=['http://localhost:5173','http://127.0.0.1:5173','http://localhost:5174','http://127.0.0.1:5174']
ROOT_URLCONF='config.urls'
DATABASES={'default':{'ENGINE':'django.db.backends.sqlite3','NAME':BASE_DIR/'db.sqlite3'}}
REST_FRAMEWORK={'UNAUTHENTICATED_USER':None,'DEFAULT_AUTHENTICATION_CLASSES':[]}
TEMPLATES=[{'BACKEND':'django.template.backends.django.DjangoTemplates','APP_DIRS':True}]
DEFAULT_AUTO_FIELD='django.db.models.BigAutoField'
USE_TZ=True
TIME_ZONE='UTC'
