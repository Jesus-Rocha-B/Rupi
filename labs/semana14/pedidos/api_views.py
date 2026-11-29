import uuid
from decimal import Decimal
from django.db import transaction
from django.db.models import F
from django.shortcuts import get_object_or_404
from rest_framework import serializers
from rest_framework.decorators import api_view
from rest_framework.response import Response
from catalogo.models import Producto
from .models import Cliente,Pedido,DetallePedido,Pago

class LineaSerializer(serializers.Serializer):
    producto=serializers.IntegerField(min_value=1)
    cantidad=serializers.IntegerField(min_value=1,max_value=100)
class PedidoEntrada(serializers.Serializer):
    cliente=serializers.PrimaryKeyRelatedField(queryset=Cliente.objects.all())
    lineas=LineaSerializer(many=True,allow_empty=False,max_length=100)

@api_view(['POST'])
@transaction.atomic
def crear_pedido(request):
    datos=PedidoEntrada(data=request.data); datos.is_valid(raise_exception=True)
    # Orden estable de bloqueos; se suman líneas repetidas antes de comprobar stock.
    cantidades={}
    for linea in datos.validated_data['lineas']:
        k=linea['producto']; cantidades[k]=cantidades.get(k,0)+linea['cantidad']
    productos={p.id:p for p in Producto.objects.select_for_update().filter(id__in=sorted(cantidades)).order_by('id')}
    if len(productos)!=len(cantidades): raise serializers.ValidationError('Producto inexistente.')
    for pk,cantidad in cantidades.items():
        p=productos[pk]
        if not p.activo or p.stock<cantidad: raise serializers.ValidationError(f'Stock insuficiente: {p.nombre}.')
    pedido=Pedido.objects.create(cliente=datos.validated_data['cliente'])
    total=Decimal('0.00')
    for pk in sorted(cantidades):
        p=productos[pk]; cantidad=cantidades[pk]
        if Producto.objects.filter(pk=pk,stock__gte=cantidad,activo=True).update(stock=F('stock')-cantidad)!=1:
            raise serializers.ValidationError('El stock cambió. Intenta nuevamente.')
        DetallePedido.objects.create(pedido=pedido,producto=p,cantidad=cantidad,precio_unitario=p.precio)
        total+=p.precio*cantidad
    pedido.total=total; pedido.save(update_fields=['total'])
    return Response({'id':pedido.id,'total':str(total),'estado':pedido.estado},status=201)

@api_view(['POST'])
@transaction.atomic
def simular_pago(request,pk):
    pedido=get_object_or_404(Pedido.objects.select_for_update(),pk=pk)
    if pedido.estado=='PAGADO':
        return Response({'pedido':pedido.id,'estado':pedido.estado,'simulado':True})
    if pedido.estado!='PENDIENTE': raise serializers.ValidationError('El pedido no está pendiente.')
    Pago.objects.create(pedido=pedido,monto=pedido.total,referencia='SIM-'+str(uuid.uuid4()))
    pedido.estado='PAGADO'; pedido.save(update_fields=['estado'])
    return Response({'pedido':pedido.id,'estado':pedido.estado,'simulado':True},status=201)
