"""Solo pruebas/migraciones aisladas; nunca sustituye la configuración de Rupi."""
from pathlib import Path
SECRET_KEY = 'solo-pruebas-locales-lab14'
INSTALLED_APPS = ['rest_framework','materiales']
DATABASES = {'default': {'ENGINE':'django.db.backends.sqlite3', 'NAME':Path(__file__).resolve().parent.parent / '.lab14-materiales.sqlite3'}}
MATERIALES_MANAGED = True
ROOT_URLCONF = 'materiales.urls'
REST_FRAMEWORK = {'UNAUTHENTICATED_USER': None}
RUPI_ORIGENES_PERMITIDOS = ['http://localhost:5173']
ALLOWED_HOSTS = ['testserver','localhost','127.0.0.1']
USE_TZ = True
TIME_ZONE = 'UTC'
DEFAULT_AUTO_FIELD = 'django.db.models.BigAutoField'
