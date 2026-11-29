from django.db import models
class Categoria(models.Model):
    nombre=models.CharField(max_length=100,unique=True)
class Producto(models.Model):
    nombre=models.CharField(max_length=120)
    precio=models.DecimalField(max_digits=10,decimal_places=2)
    stock=models.PositiveIntegerField(default=0)
    activo=models.BooleanField(default=True)
    categoria=models.ForeignKey(Categoria,on_delete=models.PROTECT,related_name='productos')
