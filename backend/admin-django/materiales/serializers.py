from django.db import transaction
from rest_framework import serializers
from .models import CategoriaMaterial, Material, ActividadMaterial

class CategoriaSerializer(serializers.ModelSerializer):
    class Meta:
        model = CategoriaMaterial
        fields = ['id','nombre']

class ActividadSerializer(serializers.ModelSerializer):
    orden = serializers.IntegerField(min_value=1, max_value=100)
    consigna = serializers.CharField(min_length=10, max_length=1000)
    class Meta:
        model = ActividadMaterial
        fields = ['id','orden','consigna']

class MaterialSerializer(serializers.ModelSerializer):
    actividades = ActividadSerializer(many=True)
    categoria_nombre = serializers.CharField(source='categoria.nombre', read_only=True)
    class Meta:
        model = Material
        fields = ['id','categoria','categoria_nombre','titulo','descripcion','estado','actividades','creado_en','actualizado_en']
        read_only_fields = ['id','creado_en','actualizado_en']

    def validate_titulo(self, value):
        if len(value.strip()) < 5:
            raise serializers.ValidationError('El título debe tener al menos 5 caracteres.')
        return value.strip()

    def validate_descripcion(self, value):
        if len(value.strip()) < 10:
            raise serializers.ValidationError('La descripción debe tener al menos 10 caracteres.')
        return value.strip()

    def validate_actividades(self, rows):
        if not 1 <= len(rows) <= 100:
            raise serializers.ValidationError('Incluye entre 1 y 100 actividades.')
        if len({r['orden'] for r in rows}) != len(rows):
            raise serializers.ValidationError('El orden de las actividades no puede repetirse.')
        return rows

    @transaction.atomic
    def create(self, validated_data):
        detalles = validated_data.pop('actividades')
        material = Material.objects.create(**validated_data)
        ActividadMaterial.objects.bulk_create([ActividadMaterial(material=material, **d) for d in detalles])
        return material

    @transaction.atomic
    def update(self, instance, validated_data):
        # Bloqueo y validación también en servidor: un publicado no se reescribe.
        instance = Material.objects.select_for_update().get(pk=instance.pk)
        if instance.estado == 'PUBLICADO':
            raise serializers.ValidationError('Un material publicado es de solo lectura.')
        detalles = validated_data.pop('actividades', None)
        for campo, valor in validated_data.items():
            setattr(instance, campo, valor)
        instance.save()
        if detalles is not None:
            instance.actividades.all().delete()
            ActividadMaterial.objects.bulk_create([ActividadMaterial(material=instance, **d) for d in detalles])
        return instance
