"""S14: categoría, cabecera de material y actividades de detalle.

En Rupi el DDL se aplica con V49. Las migraciones Django se habilitan únicamente
en la configuración de pruebas aisladas, sin modificar las tablas compartidas.
"""
import uuid
from django.conf import settings
from django.db import models

MANAGED = getattr(settings, 'MATERIALES_MANAGED', False)

class CategoriaMaterial(models.Model):
    id = models.CharField(primary_key=True, max_length=36, default=uuid.uuid4, editable=False)
    nombre = models.CharField(max_length=100, unique=True)

    class Meta:
        managed = MANAGED
        db_table = 'curriculo_material_categoria'
        ordering = ['nombre']

    def __str__(self):
        return self.nombre

class Material(models.Model):
    id = models.CharField(primary_key=True, max_length=36, default=uuid.uuid4, editable=False)
    categoria = models.ForeignKey(CategoriaMaterial, on_delete=models.PROTECT, related_name='materiales')
    titulo = models.CharField(max_length=180)
    descripcion = models.TextField()
    estado = models.CharField(max_length=12, default='BORRADOR', choices=[('BORRADOR','Borrador'), ('PUBLICADO','Publicado')])
    creado_en = models.DateTimeField(auto_now_add=True)
    actualizado_en = models.DateTimeField(auto_now=True)

    class Meta:
        managed = MANAGED
        db_table = 'curriculo_material'
        ordering = ['titulo','id']

class ActividadMaterial(models.Model):
    id = models.CharField(primary_key=True, max_length=36, default=uuid.uuid4, editable=False)
    material = models.ForeignKey(Material, on_delete=models.CASCADE, related_name='actividades')
    orden = models.PositiveIntegerField()
    consigna = models.CharField(max_length=1000)

    class Meta:
        managed = MANAGED
        db_table = 'curriculo_material_actividad'
        ordering = ['orden']
        constraints = [models.UniqueConstraint(fields=['material','orden'], name='uq_material_actividad_orden')]
