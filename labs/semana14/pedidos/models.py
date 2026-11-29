from django.db import models
from catalogo.models import Producto
class Cliente(models.Model):
    nombre=models.CharField(max_length=100)
class Pedido(models.Model):
    cliente=models.ForeignKey(Cliente,on_delete=models.PROTECT)
    estado=models.CharField(max_length=12,default='PENDIENTE',choices=[(s,s) for s in ['PENDIENTE','PAGADO','ENTREGADO','CANCELADO']])
    total=models.DecimalField(max_digits=12,decimal_places=2,default=0)
class DetallePedido(models.Model):
    pedido=models.ForeignKey(Pedido,on_delete=models.CASCADE,related_name='detalles')
    producto=models.ForeignKey(Producto,on_delete=models.PROTECT)
    cantidad=models.PositiveIntegerField()
    precio_unitario=models.DecimalField(max_digits=10,decimal_places=2)
class Pago(models.Model):
    pedido=models.OneToOneField(Pedido,on_delete=models.PROTECT,related_name='pago')
    monto=models.DecimalField(max_digits=12,decimal_places=2)
    estado=models.CharField(max_length=12,default='SIMULADO',choices=[('SIMULADO','Simulado')])
    referencia=models.CharField(max_length=60,unique=True)
