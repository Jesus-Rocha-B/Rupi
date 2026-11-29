from django.core.management.base import BaseCommand
from catalogo.models import Categoria,Producto
from pedidos.models import Cliente
class Command(BaseCommand):
    help='Crea datos de práctica, sin sobrescribir stock existente.'
    def handle(self,*args,**options):
        bebidas,_=Categoria.objects.get_or_create(nombre='Bebidas')
        comidas,_=Categoria.objects.get_or_create(nombre='Comidas')
        for nombre,precio,stock,cat in [('Café americano','6.50',50,bebidas),('Capuchino','9.00',40,bebidas),('Torta de chocolate','10.50',5,comidas),('Jugo de naranja','7.00',0,bebidas),('Tostada','4.50',10,comidas)]:
            Producto.objects.get_or_create(nombre=nombre,defaults={'precio':precio,'stock':stock,'categoria':cat})
        cliente,_=Cliente.objects.get_or_create(nombre='Cliente de práctica')
        self.stdout.write(f'Categorías: {Categoria.objects.count()}; productos: {Producto.objects.count()}; cliente de práctica: {cliente.pk}')
